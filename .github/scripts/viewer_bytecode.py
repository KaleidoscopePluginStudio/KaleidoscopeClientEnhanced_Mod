"""Verify the optional APIs against the raw Fabric artifacts Gradle resolved for each target."""
from __future__ import annotations

from contextlib import ExitStack
import os
from pathlib import Path
import re
from zipfile import ZipFile

from classfile import ClassFile, instructions

ROOT = Path(__file__).resolve().parents[2]
CACHE = Path(os.getenv('GRADLE_USER_HOME', Path.home() / '.gradle')) / 'caches/modules-2/files-2.1'
PACKAGES = ('snownee/jade/', 'mezz/jei/', 'me/shedaniel/rei/', 'me/shedaniel/math/', 'mcp/mobius/waila/')


def artifact(gav: str) -> Path:
    group, name, version = gav.split(':')
    files = list((CACHE / group / name / version).glob(f'*/{name}-{version}.jar'))
    if len(files) != 1:
        raise ValueError(f'Expected one pinned dependency for {gav}, got {files}')
    return files[0]


def targets():
    gradle = (ROOT / 'build.gradle').read_text(encoding='utf-8')
    def versions(name):
        table = gradle.split(f'def {name} = [', 1)[1].split('\n]', 1)[0]
        return dict(re.findall(r"'([0-9.]+)'\s*:\s*'([^']+)'", table))
    jade = versions('jadeVersions')
    wthit = versions('wthitVersions')
    viewers = re.findall(r"'([0-9.]+)'\s*:\s*\['(maven.modrinth:rei:[^']+)',\s*'([^']+)'\]", gradle)
    if set(jade) != set(wthit) or set(jade) != {mc for mc, _, _ in viewers} or len(jade) != 10:
        raise ValueError('Incomplete optional viewer pins')
    for mc, rei, jei in viewers:
        yield mc, [artifact(rei), artifact(jei), artifact('maven.modrinth:jade:' + jade[mc]),
                   artifact('maven.modrinth:wthit:' + wthit[mc]), ROOT / 'build/viewer-math/basic-math.jar']


def audit(mod, dependencies):
    with ExitStack() as stack:
        raw = [stack.enter_context(ZipFile(p)) for p in dependencies]
        classes = {path[:-6]: jar for jar in raw for path in jar.namelist() if path.endswith('.class')}
        cache = {}
        def load(owner):
            if owner not in cache:
                if owner not in classes:
                    raise ValueError(f'{mod.name}: missing viewer class {owner}')
                cache[owner] = ClassFile(classes[owner].read(owner + '.class'))
            return cache[owner]

        def resolve(owner, name, desc, static):
            todo, visited = [owner], set()
            for cls in todo:
                if cls in visited or cls not in classes:
                    continue
                visited.add(cls)
                file = load(cls)
                for member in file.members:
                    if (member.name, member.desc, member.static) == (name, desc, static):
                        return
                todo.extend(file.parents)
            raise ValueError(f'{mod.name}: missing viewer member {owner}.{name}{desc} (static={static})')

        seen, methods = set(), set()
        with ZipFile(mod) as jar:
            for path in jar.namelist():
                if not path.endswith('.class'):
                    continue
                cls = ClassFile(jar.read(path))
                for index in cls.classes:
                    owner = cls.class_name(index)
                    if owner.startswith(PACKAGES):
                        load(owner)
                        seen.add(owner)
                for member in cls.members:
                    for op, index in instructions(member.code):
                        if index is None:
                            continue
                        owner, name, desc = cls.reference(index)
                        if owner.startswith(PACKAGES):
                            methods.add((owner, name, desc, op in (178, 179, 184)))
        for ref in sorted(methods):
            resolve(*ref)
        # The optional JEI injection targets are strings rather than method references.
        subtype = 'mezz/jei/library/ingredients/subtypes/SubtypeManager'
        ingredient = 'Lmezz/jei/api/ingredients/IIngredientTypeWithSubtypes;'
        for other in ['Ljava/lang/Object;', 'Lmezz/jei/api/ingredients/ITypedIngredient;']:
            resolve(subtype, 'getSubtypeData', '(' + ingredient + other +
                    'Lmezz/jei/api/ingredients/subtypes/UidContext;)Ljava/lang/Object;', False)
        resolve(subtype, 'hasSubtypes', f'({ingredient}Ljava/lang/Object;)Z', False)
        for prefix in PACKAGES:
            if not any(cls.startswith(prefix) for cls in seen):
                raise ValueError(f'{mod.name}: no references to {prefix}')
        return len(seen), len(methods)


def main():
    for mc, dependencies in targets():
        mod, = (ROOT / 'build/libs').glob(f'KaleidoscopeClientEnhanced-*+mc{mc}.jar')
        classes, methods = audit(mod, dependencies)
        print(f'OK {mc}: {classes} viewer classes, {methods} API references and 3 JEI injection targets')


if __name__ == '__main__':
    main()
