"""Check shipped class references and Mixin selectors against one pinned client."""
from __future__ import annotations

import json
import re
import zipfile
from collections import Counter
from pathlib import Path

from classfile import ClassFile, instructions

MC_PREFIXES = ('net/minecraft/', 'com/mojang/blaze3d/', 'com/mojang/math/', 'com/mojang/renderpearl/')
OBJECT = re.compile(r'L([^;]+);')
PARAM = re.compile(r'\[*(?:L[^;]+;|[ZBCSIFJD])')


class Client:
    def __init__(self, jar, tiny):
        self.jar = jar
        self.raw = {}
        self.names = {}
        self.symbols = {}
        self.index = {}
        if tiny is not None:
            lines = iter(tiny.decode().splitlines())
            if next(lines) != 'tiny\t2\t0\tofficial\tintermediary':
                raise ValueError('wrong mapping namespaces')
            for line in lines:
                cols = line.split('\t')
                if cols[0] == 'c':
                    _, owner, mapped = cols
                    self.names[owner] = mapped
                elif cols[0] == '' and cols[1] in ('f', 'm'):
                    _, _, desc, name, mapped = cols
                    self.symbols[owner, name, desc] = mapped
                else:
                    raise ValueError(f'unhandled mapping: {line}')
            if not self.names or not self.symbols:
                raise ValueError('empty mappings')
        self.official = {v: k for k, v in self.names.items()}

    def load(self, owner):
        if owner not in self.raw:
            file = owner + '.class'
            self.raw[owner] = ClassFile(self.jar.read(file)) if file in self.jar.NameToInfo else None
        return self.raw[owner]

    def hierarchy(self, owner):
        todo = [owner]
        seen = set()
        for name in todo:
            if name not in seen:
                seen.add(name)
                yield name
                cls = self.load(name)
                if cls:
                    todo.extend(cls.parents)

    def translate(self, owner, name, desc):
        # Tiny stores virtual method names at their declaring class/interface,
        # not necessarily at the instruction owner or overriding class.
        if self.names:
            if not name.startswith('<'):
                for parent in self.hierarchy(owner):
                    mapped = self.symbols.get((parent, name, desc))
                    if mapped:
                        name = mapped
                        break
            desc = OBJECT.sub(lambda m: 'L' + self.names.get(m[1], m[1]) + ';', desc)
            owner = self.names.get(owner, owner)
        return owner, name, desc

    def require(self, owner):
        raw = self.official.get(owner, owner)
        cls = self.load(raw)
        if not cls:
            raise ValueError(f'missing class {owner}')
        return cls

    def resolve(self, owner, name, desc=None, *, declared=False):
        cls = self.require(owner)
        for raw in self.hierarchy(cls.name):
            current = self.load(raw)
            if not current:
                continue
            if raw not in self.index:
                self.index[raw] = {self.translate(raw, m.name, m.desc)[1:]: m for m in current.members}
            members = self.index[raw]
            if desc is not None:
                if (name, desc) in members:
                    return desc, members[name, desc]
            else:
                hits = [(d, m) for (n, d), m in members.items() if n == name and d.startswith('(')]
                if len(hits) > 1:
                    raise ValueError(f'ambiguous method {owner}.{name}: descriptor needed')
                if hits:
                    return hits[0]
            if declared or name.startswith('<'):
                break
        raise ValueError(f'missing member {owner}.{name}{desc or ""}')


def params(desc):
    args, result = desc[1:].split(')')
    return PARAM.findall(args), result


def check_at(client, target, method, at, selector, handler, kind, options):
    point = at['value']
    ordinal = at.get('ordinal', -1)
    if not method.code:
        raise ValueError('no target bytecode')
    if point == 'HEAD':
        count = 1
    elif point in ('RETURN', 'TAIL'):
        count = sum(172 <= op <= 177 for op, _ in instructions(method.code))
    elif point in ('INVOKE', 'FIELD'):
        ref = selector(at['target'])
        pattern = r'L([^;]+);([^(:]+)(\(.*\).+)' if point == 'INVOKE' else r'L([^;]+);([^:]+):(.+)'
        match = re.fullmatch(pattern, ref)
        if not match:
            raise ValueError(f'invalid @At selector {ref}')
        matches = []
        for op, index in instructions(method.code):
            if index is None or (op >= 182) != (point == 'INVOKE'):
                continue
            if at.get('opcode', -1) not in (-1, op):
                continue
            if client.translate(*target.reference(index)) == match.groups():
                matches.append(op)
        count = len(matches)
        if kind == 'WrapOperation' and count > max(ordinal, 0):
            args, result = params(match[3])
            if matches[max(ordinal, 0)] != 184:  # non-static invocations take a receiver
                args.insert(0, 'L' + match[1] + ';')
            args.append('Lcom/llamalad7/mixinextras/injector/wrapoperation/Operation;')
            if params(handler.desc) != (args, result):
                raise ValueError(f'@WrapOperation signature mismatch {handler.desc} vs {ref}')
        if kind in ('ModifyArg', 'ModifyExpressionValue'):
            args, result = params(match[3])
            hargs, hresult = params(handler.desc)
            if kind == 'ModifyArg':
                index = options.get('index', -1)
                if index == -1 and args.count(hresult) != 1:
                    raise ValueError(f'ambiguous @ModifyArg {ref}')
                if index < -1 or index >= len(args):
                    raise ValueError(f'bad @ModifyArg index {index} for {ref}')
                result = hresult if index == -1 else args[index]
            if not hargs or hargs[0] != result or hresult != result:
                raise ValueError(f'{kind} signature mismatch {handler.desc} vs {ref}')
    else:
        raise ValueError(f'unsupported @At {point}')
    if count <= max(ordinal, 0):
        raise ValueError(f'@At {at} matched {count} instruction(s)')


def check_mixin(client, cls, mappings, counts):
    targets = cls.annotations['Lorg/spongepowered/asm/mixin/Mixin;']['value']
    if not targets:
        raise ValueError('empty @Mixin targets')

    def selector(text):
        if mappings is None or text.startswith('Ljava/'):
            return text
        if text not in mappings:
            raise ValueError(f'missing refmap entry {text}')
        return mappings[text]

    for descriptor in targets:
        owner = descriptor[1:-1]
        target = client.require(owner)
        checked = 0
        for member in cls.members:
            for annotation, options in member.annotations.items():
                if not annotation.startswith(('Lorg/spongepowered/asm/mixin/', 'Lcom/llamalad7/mixinextras/')):
                    continue
                kind = annotation.rsplit('/', 1)[-1][:-1]
                if kind in ('Unique', 'Final', 'Mutable'):
                    continue
                if kind in ('Shadow', 'Accessor', 'Invoker'):
                    desc = member.desc
                    name = member.name
                    if kind != 'Shadow':
                        if kind == 'Accessor':
                            args, result = params(desc)
                            if result == 'V' and len(args) == 1:
                                desc = args[0]
                            elif result != 'V' and not args:
                                desc = result
                            else:
                                raise ValueError(f'bad accessor signature {desc}')
                        name = selector(options['value'])
                        if mappings is not None:
                            suffix = (':' if kind == 'Accessor' else '') + desc
                            if not name.endswith(suffix):
                                raise ValueError(f'{kind} descriptor mismatch {name} vs {desc}')
                            name = name[:-len(suffix)]
                    _, actual = client.resolve(owner, name, desc)
                    if actual.static != member.static:
                        raise ValueError(f'{kind} static mismatch {name}')
                    counts['members'] += 1
                    checked += 1
                    continue
                if kind not in ('Inject', 'ModifyArg', 'ModifyExpressionValue', 'WrapOperation'):
                    raise ValueError(f'unhandled Mixin annotation {annotation}')
                ats = options['at']
                if not isinstance(ats, list):
                    ats = [ats]
                if not ats or not options['method']:
                    raise ValueError(f'empty selector @{kind}')
                for text in options['method']:
                    ref = selector(text)
                    if mappings is not None and not ref.startswith(f'L{owner};'):
                        raise ValueError(f'wrong target owner {ref} for {owner}')
                    name, sep, tail = ref.removeprefix(f'L{owner};').partition('(')
                    desc, method = client.resolve(owner, name, sep + tail if sep else None, declared=True)
                    if kind == 'Inject':
                        args, result = params(desc)
                        hargs, hresult = params(member.desc)
                        cb = 'Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo'
                        cb += ';' if result == 'V' else 'Returnable;'
                        if (hargs not in ([cb], args + [cb]) or hresult != 'V' or method.static != member.static):
                            raise ValueError(f'@Inject signature mismatch {member.desc} vs {ref}')
                    for _, at in ats:
                        check_at(client, target, method, at, selector, member, kind, options)
                        counts['at'] += 1
                    checked += 1
                    counts['injectors'] += 1
        # State extensions only contribute @Unique fields and an interface.
        if not checked and not any('Lorg/spongepowered/asm/mixin/Unique;' in m.annotations for m in cls.members):
            raise ValueError(f'no supported Mixin members for {owner}')
    counts['mixins'] += 1


def audit(mod: Path, version: str, jar: Path, tiny: bytes | None):
    counts = Counter()
    errors = []
    with zipfile.ZipFile(jar) as vanilla, zipfile.ZipFile(mod) as z:
        if json.loads(vanilla.read('version.json'))['id'] != version:
            raise ValueError(f'wrong version in {jar}')
        client = Client(vanilla, tiny)
        cfg = json.loads(z.read('kaleidoscope-client-enhanced.mixins.json'))
        mixins = {(cfg['package'] + '.' + s).replace('.', '/') for s in cfg['client']}
        optional = json.loads(z.read('kaleidoscope-viewers.mixins.json'))
        viewer_mixins = {(optional['package'] + '.' + s).replace('.', '/') for s in optional['client']}
        if optional['required'] or viewer_mixins != {'ict/minesunshineone/kaleido/enhanced/mixin/viewer/' + s for s in ('JeiIdentityMixin', 'BridgeCatalogMixin')}:
            raise ValueError('unexpected viewer mixin declarations')
        mappings = json.loads(z.read(cfg['refmap']))['mappings'] if tiny else None
        references, classes = set(), set()
        static_uses = {}
        for path in z.namelist():
            if not path.endswith('.class'):
                continue
            cls = ClassFile(z.read(path), annotations=True)
            if cls.name + '.class' != path:
                raise ValueError(f'class name does not match path: {path}')
            for i in cls.classes:
                name = cls.class_name(i)
                if name.startswith('['):
                    classes.update(OBJECT.findall(name))
                else:
                    classes.add(name)
            references.update(cls.reference(i) for i in cls.refs)
            for member in cls.members:
                classes.update(OBJECT.findall(member.desc))
                for op, index in instructions(member.code):
                    if index is not None:
                        ref = cls.reference(index)
                        static_uses.setdefault(ref, set()).add(op in (178, 179, 184))
            if cls.name in viewer_mixins:
                # Optional mods are absent from the vanilla target jar. Check their exact injection
                # contract separately; their Minecraft references still pass the same checks below.
                target = cls.annotations.get('Lorg/spongepowered/asm/mixin/Mixin;', {})
                hooks = [m.annotations['Lorg/spongepowered/asm/mixin/injection/Inject;'] for m in cls.members
                         if 'Lorg/spongepowered/asm/mixin/injection/Inject;' in m.annotations]
                subtype = 'getSubtypeData(Lmezz/jei/api/ingredients/IIngredientTypeWithSubtypes;'
                suffix = 'Lmezz/jei/api/ingredients/subtypes/UidContext;)Ljava/lang/Object;'
                expected = {subtype + 'Ljava/lang/Object;' + suffix,
                            subtype + 'Lmezz/jei/api/ingredients/ITypedIngredient;' + suffix, 'hasSubtypes'}
                owner = 'mezz.jei.library.ingredients.subtypes.SubtypeManager'
                if cls.name.endswith('/BridgeCatalogMixin'):
                    owner = 'cc.cebridge.client.ViewerHooks'
                    expected = {'changed()V'}
                    if len(hooks) != 2 or {at['value'] for h in hooks for _, at in h['at']} != {'HEAD', 'RETURN'}:
                        errors.append(f'incomplete catalog handoff {cls.name}')
                elif len(hooks) != len(expected):
                    errors.append(f'incomplete subtype integration {cls.name}')
                if ('Lorg/spongepowered/asm/mixin/Pseudo;' not in cls.annotations or target.get('remap') != 0
                        or target.get('targets') != [owner] or {m for h in hooks for m in h['method']} != expected):
                    errors.append(f'invalid optional integration {cls.name}')
                counts['viewer_mixins'] += 1
            elif 'Lorg/spongepowered/asm/mixin/Mixin;' in cls.annotations and cls.name not in mixins:
                errors.append(f'undeclared Mixin {cls.name}')
            if cls.name in mixins:
                try:
                    check_mixin(client, cls, mappings.get(cls.name, {}) if tiny else None, counts)
                except (KeyError, ValueError) as exc:
                    errors.append(f'{cls.name}: {exc}')
        for owner, name, desc in sorted(references):
            classes.update(OBJECT.findall(desc))
            if owner.startswith(MC_PREFIXES):
                try:
                    # JVM method references may use the concrete receiver for JDK methods.
                    jdk_base = {('ordinal', '()I'): 'java/lang/Enum',
                                ('equals', '(Ljava/lang/Object;)Z'): 'java/lang/Object'}.get((name, desc))
                    if not jdk_base or jdk_base not in client.hierarchy(client.require(owner).name):
                        _, actual = client.resolve(owner, name, desc)
                        uses = static_uses.get((owner, name, desc))
                        if uses and uses != {actual.static}:
                            raise ValueError(f'static mismatch {owner}.{name}{desc}')
                    counts['references'] += 1
                except ValueError as exc:
                    errors.append(str(exc))
        for owner in sorted(classes):
            if owner.startswith(MC_PREFIXES):
                try:
                    client.require(owner)
                except ValueError as exc:
                    errors.append(str(exc))
        if counts['viewer_mixins'] != len(viewer_mixins) or counts['mixins'] != len(cfg['client']) or not all(counts[k] for k in ('references', 'members', 'injectors', 'at')):
            errors.append(f'incomplete coverage: {dict(counts)}')
    if errors:
        raise ValueError(f'{len(errors)} bytecode error(s):\n  ' + '\n  '.join(errors[:20]))
    return ', '.join(f'{k}={v}' for k, v in sorted(counts.items()))
