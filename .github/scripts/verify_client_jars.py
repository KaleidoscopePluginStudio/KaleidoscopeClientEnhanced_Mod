#!/usr/bin/env python3
"""Audit all 10 KaleidoscopeClientEnhanced Fabric client JARs and optionally emit SHA256SUMS + release notes."""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import struct
import subprocess
import zipfile
from dataclasses import dataclass
from pathlib import Path

from client_bytecode import audit as audit_bytecode
from mc_releases import RELEASES, inputs

EXPECTED_TARGETS: list[tuple[str, str, str, str, int, bool, str, str]] = [
    # (mc_tag, expected_depends_mc, expected_depends_loader, expected_depends_java, max_major, require_refmap, covers_label, loader_desc)
    ("1.21.1", ">=1.21 <=1.21.1", ">=0.16.0", ">=21", 65, True, "`1.21` / `1.21.1`", "Fabric Loader `>=0.16.0`"),
    ("1.21.3", ">=1.21.2 <=1.21.3", ">=0.16.7", ">=21", 65, True, "`1.21.2` / `1.21.3`", "Fabric Loader `>=0.16.7`"),
    ("1.21.4", "1.21.4", ">=0.16.14", ">=21", 65, True, "`1.21.4`", "Fabric Loader `>=0.16.14`"),
    ("1.21.5", "1.21.5", ">=0.16.10", ">=21", 65, True, "`1.21.5`", "Fabric Loader `>=0.16.10`"),
    ("1.21.8", ">=1.21.6 <=1.21.8", ">=0.16.14", ">=21", 65, True, "`1.21.6`–`1.21.8`", "Fabric Loader `>=0.16.14`"),
    ("1.21.10", ">=1.21.9 <=1.21.10", ">=0.17.2", ">=21", 65, True, "`1.21.9` / `1.21.10`", "Fabric Loader `>=0.17.2`"),
    ("1.21.11", "1.21.11", ">=0.18.4", ">=21", 65, True, "`1.21.11`", "Fabric Loader `>=0.18.4`"),
    ("26.1", "~26.1", ">=0.18.5", ">=25", 69, False, "`26.1`–`26.1.2` (`~26.1`)", "Fabric Loader `>=0.18.5`"),
    ("26.2", "~26.2", ">=0.19.0", ">=25", 69, False, "`26.2` (`~26.2`)", "Fabric Loader `>=0.19.0`"),
    ("26.3", "26.3", ">=0.19.3", ">=25", 69, False, "`26.3`", "Fabric Loader `>=0.19.3`"),
]

REQUIRED_COMMON_CLASSES = [
    "ict/minesunshineone/kaleido/enhanced/wire/CapabilityBindings.class",
    "ict/minesunshineone/kaleido/enhanced/wire/ShapeSections.class",
    "ict/minesunshineone/kaleido/enhanced/SectionShapeClient.class",
    "ict/minesunshineone/kaleido/enhanced/wire/EffectStatusCache.class",
    "ict/minesunshineone/kaleido/enhanced/wire/EnhancedWire.class",
    "ict/minesunshineone/kaleido/enhanced/wire/EnhancedConfigData.class",
    "ict/minesunshineone/kaleido/enhanced/wire/EnhancedEffectNames.class",
    "ict/minesunshineone/kaleido/enhanced/wire/EffectStatusLayout.class",
    "ict/minesunshineone/kaleido/enhanced/wire/EnhancedMath.class",
]

REQUIRED_TEXTURES = [
    "assets/kaleidoscopecookery/textures/gui/trash_can_overlay.png",
    "assets/kaleidoscope_cookery/textures/gui/trash_can_overlay.png",
]

PNG_MAGIC = b"\x89PNG\r\n\x1a\n"
UNMAPPED_MC_PATTERN = re.compile(r"net/minecraft/(?!class_\d+)")
JAR_NAME_PATTERN = re.compile(r"^KaleidoscopeClientEnhanced-([0-9A-Za-z._-]+)\+mc([0-9.]+)\.jar$")


@dataclass
class JarAudit:
    mc_tag: str
    covers_label: str
    path: Path
    size_bytes: int
    sha256: str
    max_major: int
    class_count: int
    refmap_entries: int
    loader_desc: str


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with open(path, "rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def detect_version(libs_dir: Path, explicit_version: str | None) -> str:
    if explicit_version:
        return explicit_version
    versions: set[str] = set()
    for jar in sorted(libs_dir.glob("*.jar")):
        match = JAR_NAME_PATTERN.match(jar.name)
        if match:
            versions.add(match.group(1))
    if len(versions) != 1:
        raise SystemExit(
            f"ERROR: Could not uniquely detect mod version from JARs in {libs_dir}; found versions={sorted(versions)}"
        )
    return next(iter(versions))


def audit_refmap(zf: zipfile.ZipFile, jar_name: str) -> int:
    refmap_name = "kaleidoscope-client-enhanced.refmap.json"
    if refmap_name not in zf.namelist():
        raise SystemExit(f"ERROR: {jar_name}: missing {refmap_name}")
    data = json.loads(zf.read(refmap_name).decode("utf-8"))
    mappings = data.get("mappings")
    if not isinstance(mappings, dict) or not mappings:
        raise SystemExit(f"ERROR: {jar_name}: {refmap_name} has empty or invalid 'mappings'")

    named_intermediary = data.get("data", {}).get("named:intermediary")
    if named_intermediary is not None and named_intermediary != mappings:
        raise SystemExit(f"ERROR: {jar_name}: inconsistent named:intermediary mappings")

    unmapped: list[str] = []
    entry_count = 0
    for mixin_cls, entries in mappings.items():
        if not isinstance(entries, dict):
            raise SystemExit(f"ERROR: {jar_name}: invalid refmap block mappings.{mixin_cls}")
        for key, mapped in entries.items():
            entry_count += 1
            if not isinstance(mapped, str) or not mapped.strip() or UNMAPPED_MC_PATTERN.search(mapped):
                unmapped.append(f"mappings:{mixin_cls}:{key} -> {mapped!r}")

    if entry_count == 0:
        raise SystemExit(f"ERROR: {jar_name}: {refmap_name} has 0 mapping entries")
    if unmapped:
        preview = "\n  ".join(unmapped[:10])
        raise SystemExit(
            f"ERROR: {jar_name}: found {len(unmapped)} unmapped Intermediary refmap entries:\n  {preview}"
        )
    return entry_count


def verify_releases(audits: list[JarAudit], cache: Path, strict: bool, download: bool) -> None:
    by_tag = {a.mc_tag: a.path for a in audits}
    expected = {"1.21", *(f"1.21.{i}" for i in range(1, 12)), "26.1", "26.1.1", "26.1.2", "26.2", "26.3"}
    if set(RELEASES) != expected or {row[0] for row in RELEASES.values()} != set(by_tag):
        raise SystemExit("ERROR: expected 17 distinct releases covering all 10 JARs")
    # Check routing independently against the dependency ranges required on the shipped JARs.
    for tag, constraint, *_ in EXPECTED_TARGETS:
        if constraint.startswith(">="):
            lower, upper = constraint[2:].split(" <=")
            versions = sorted(expected, key=lambda v: tuple(map(int, v.split("."))))
            covered = set(versions[versions.index(lower):versions.index(upper) + 1])
        elif constraint.startswith("~"):
            covered = {v for v in expected if v == tag or v.startswith(tag + ".")}
        else:
            covered = {constraint}
        if covered != {v for v, row in RELEASES.items() if row[0] == tag}:
            raise SystemExit(f"ERROR: MC {tag} audit matrix disagrees with {constraint}")
    failures = []
    verified = 0
    for version, (tag, _, _) in RELEASES.items():
        label = f"MC {version} <- {by_tag[tag].name}"
        try:
            try:
                client, tiny = inputs(version, cache, download)
            except FileNotFoundError as exc:
                if strict or download:
                    raise
                print(f"SKIP {label}: missing {exc} (use --download to populate cache)")
                continue
            if (tiny is not None) != version.startswith("1.21"):
                raise ValueError("unexpected mapping namespace")
            summary = audit_bytecode(by_tag[tag], version, client, tiny)
            print(f"OK {label}: {summary}", flush=True)
            verified += 1
        except (OSError, ValueError, KeyError, zipfile.BadZipFile) as exc:
            failures.append(f"{label}: {exc}")
    if failures or (strict and verified != len(expected)):
        raise SystemExit(f"ERROR: verified {verified}/17 releases\n" + "\n".join(failures))
    print(f"Minecraft bytecode: {verified}/17 verified" + (" (partial offline check)" if verified < 17 else ""))


def audit_jar(
    jar_path: Path,
    mod_version: str,
    mc_tag: str,
    expected_mc: str,
    expected_loader: str,
    expected_java: str,
    max_allowed_major: int,
    require_refmap: bool,
    covers_label: str,
    loader_desc: str,
) -> JarAudit:
    if not jar_path.is_file():
        raise SystemExit(f"ERROR: missing expected JAR: {jar_path}")

    with zipfile.ZipFile(jar_path) as zf:
        entries = set(zf.namelist())
        if len(entries) != len(zf.infolist()):
            raise SystemExit(f"ERROR: {jar_path.name}: duplicate ZIP entries")

        # 1. fabric.mod.json metadata
        if "fabric.mod.json" not in entries:
            raise SystemExit(f"ERROR: {jar_path.name}: missing fabric.mod.json")
        meta = json.loads(zf.read("fabric.mod.json").decode("utf-8"))
        if meta.get("id") != "kaleidoscope_client_enhanced":
            raise SystemExit(f"ERROR: {jar_path.name}: unexpected mod id {meta.get('id')!r}")
        if meta.get("version") != mod_version or "${" in str(meta.get("version", "")):
            raise SystemExit(
                f"ERROR: {jar_path.name}: expected fabric.mod.json version={mod_version!r}, got {meta.get('version')!r}"
            )
        if meta.get("license") != "MIT":
            raise SystemExit(f"ERROR: {jar_path.name}: expected license='MIT', got {meta.get('license')!r}")
        if meta.get("environment") != "client":
            raise SystemExit(f"ERROR: {jar_path.name}: expected environment='client', got {meta.get('environment')!r}")

        depends = meta.get("depends", {})
        jade_entry = "ict.minesunshineone.kaleido.enhanced.jade.JadeBlockHudPlugin"
        if meta.get("entrypoints", {}).get("jade") != [jade_entry] or jade_entry.replace(".", "/") + ".class" not in entries:
            raise SystemExit(f"ERROR: {jar_path.name}: missing Jade plugin or entrypoint")
        if "jade" in depends or "fabric-api" in depends or any(name.startswith("snownee/jade/") for name in entries):
            raise SystemExit(f"ERROR: {jar_path.name}: Jade integration must remain optional and unbundled")
        if depends.get("minecraft") != expected_mc:
            raise SystemExit(
                f"ERROR: {jar_path.name}: expected depends.minecraft={expected_mc!r}, got {depends.get('minecraft')!r}"
            )
        if depends.get("fabricloader") != expected_loader:
            raise SystemExit(
                f"ERROR: {jar_path.name}: expected depends.fabricloader={expected_loader!r}, got {depends.get('fabricloader')!r}"
            )
        if depends.get("java") != expected_java:
            raise SystemExit(
                f"ERROR: {jar_path.name}: expected depends.java={expected_java!r}, got {depends.get('java')!r}"
            )

        if meta.get("breaks") != {"kaleido_tundra_prediction": "*"} or "conflicts" in meta:
            raise SystemExit(f"ERROR: {jar_path.name}: unexpected legacy mod dependency metadata")

        # 2. Mixin config & referenced mixin classes
        mixin_cfg_name = "kaleidoscope-client-enhanced.mixins.json"
        viewer_cfg = "kaleidoscope-viewers.mixins.json"
        if meta.get("mixins") != [mixin_cfg_name, viewer_cfg] or not {mixin_cfg_name, viewer_cfg} <= set(entries):
            raise SystemExit(f"ERROR: {jar_path.name}: missing core or optional viewer mixin descriptor")
        viewer = json.loads(zf.read(viewer_cfg))
        if (viewer.get("required") is not False or viewer.get("client") != ["JeiIdentityMixin", "BridgeCatalogMixin"]
                or viewer.get("package") != "ict.minesunshineone.kaleido.enhanced.mixin.viewer"
                or viewer.get("mixins") or viewer.get("server")
                or any("ict/minesunshineone/kaleido/enhanced/mixin/viewer/" + name + ".class" not in entries for name in viewer["client"])):
            raise SystemExit(f"ERROR: {jar_path.name}: invalid optional viewer mixins")
        for key, impl in (("jei_mod_plugin", "JeiIntegration"), ("rei_client", "ReiIntegration")):
            name = "ict.minesunshineone.kaleido.enhanced." + impl
            if meta["entrypoints"].get(key) != [name] or name.replace(".", "/") + ".class" not in entries:
                raise SystemExit(f"ERROR: {jar_path.name}: missing {key}")
        wthit = json.loads(zf.read("waila_plugins.json"))["ict_kaleidoscope:inspection"]
        if (wthit["side"] != "client" or wthit["entrypoints"]["client"] != "ict.minesunshineone.kaleido.enhanced.WthitIntegration"
                or "ict/minesunshineone/kaleido/enhanced/WthitIntegration.class" not in entries
                or {"wthit", "jei", "roughlyenoughitems"}.intersection(depends)
                or any(s.startswith(("mezz/jei/", "me/shedaniel/rei/", "mcp/mobius/waila/")) for s in entries)):
            raise SystemExit(f"ERROR: {jar_path.name}: viewers must remain optional and unbundled")
        mixin_cfg = json.loads(zf.read(mixin_cfg_name).decode("utf-8"))
        mixin_pkg = mixin_cfg.get("package", "").replace(".", "/")
        client_mixins = mixin_cfg.get("client", [])
        if require_refmap and mixin_cfg.get("refmap") != "kaleidoscope-client-enhanced.refmap.json":
            raise SystemExit(f"ERROR: {jar_path.name}: incorrect Mixin refmap")
        if (not mixin_pkg or not client_mixins or len(set(client_mixins)) != len(client_mixins)
                or mixin_cfg.get("mixins") or mixin_cfg.get("server")):
            raise SystemExit(f"ERROR: {jar_path.name}: invalid mixin config {mixin_cfg_name}")
        for mixin_name in client_mixins:
            cls_path = f"{mixin_pkg}/{mixin_name.replace('.', '/')}.class"
            if cls_path not in entries:
                raise SystemExit(f"ERROR: {jar_path.name}: missing declared mixin class {cls_path}")
            cls_bytes = zf.read(cls_path)
            if b"Lorg/spongepowered/asm/mixin/injection/Redirect;" in cls_bytes:
                raise SystemExit(
                    f"ERROR: {jar_path.name}: forbidden @Redirect found in {cls_path} "
                    "(use MixinExtras @ModifyExpressionValue/@WrapOperation or @Inject for mod compatibility)"
                )

        # 3. Bundled :common classes & shared textures
        missing_common = [c for c in REQUIRED_COMMON_CLASSES if c not in entries]
        if missing_common:
            raise SystemExit(f"ERROR: {jar_path.name}: missing bundled :common classes: {missing_common}")

        for tex in REQUIRED_TEXTURES:
            if tex not in entries:
                raise SystemExit(f"ERROR: {jar_path.name}: missing bundled texture {tex}")
            if not zf.read(tex).startswith(PNG_MAGIC):
                raise SystemExit(f"ERROR: {jar_path.name}: invalid PNG header in {tex}")

        # 4. Intermediary refmap verification for 1.21.x
        refmap_entries = audit_refmap(zf, jar_path.name) if require_refmap else 0

        # 5. Bytecode major version check across all classes
        max_major = 0
        class_count = 0
        for info in zf.infolist():
            if not info.filename.endswith(".class"):
                continue
            class_count += 1
            with zf.open(info) as stream:
                header = stream.read(8)
            if len(header) != 8 or header[:4] != b"\xca\xfe\xba\xbe":
                raise SystemExit(f"ERROR: {jar_path.name}: invalid class header in {info.filename}")
            major = struct.unpack(">H", header[6:8])[0]
            limit = 65 if "/wire/" in info.filename else max_allowed_major
            if major > limit:
                raise SystemExit(
                    f"ERROR: {jar_path.name}: {info.filename} has class major {major} > allowed {limit}"
                )
            max_major = max(max_major, major)

        if class_count == 0:
            raise SystemExit(f"ERROR: {jar_path.name}: contains no .class files")
        if max_major != max_allowed_major:
            raise SystemExit(
                f"ERROR: {jar_path.name}: expected max class major {max_allowed_major}, got {max_major}"
            )

    digest = sha256_file(jar_path)
    size_bytes = jar_path.stat().st_size
    refmap_msg = f", refmap_entries={refmap_entries}" if require_refmap else ""
    print(
        f"OK {jar_path.name}: size={size_bytes / 1024:.1f} KiB, "
        f"classes={class_count}, maxMajor={max_major}{refmap_msg}"
    )
    return JarAudit(
        mc_tag=mc_tag,
        covers_label=covers_label,
        path=jar_path,
        size_bytes=size_bytes,
        sha256=digest,
        max_major=max_major,
        class_count=class_count,
        refmap_entries=refmap_entries,
        loader_desc=loader_desc,
    )


def git_out(*args: str) -> str:
    res = subprocess.run(["git", *args], capture_output=True, text=True)
    return res.stdout.strip() if res.returncode == 0 else ""


def collect_changelog(current_tag: str, repo_slug: str) -> tuple[str, str]:
    tags = [t for t in git_out("tag", "--sort=-v:refname", "--merged", "HEAD").splitlines() if t]
    prev_tag = next((t for t in tags if t != current_tag), "")
    if prev_tag:
        raw = git_out("log", "--no-merges", "--pretty=format:%h\t%s", f"{prev_tag}..HEAD")
    else:
        raw = git_out("log", "--no-merges", "-n", "25", "--pretty=format:%h\t%s")

    groups: dict[str, list[str]] = {"feat": [], "fix": [], "perf": [], "build": [], "other": []}
    for line in raw.splitlines():
        if "\t" not in line:
            continue
        sha, subj = line.split("\t", 1)
        s_low = subj.lower()
        link = f"[`{sha}`](https://github.com/{repo_slug}/commit/{sha})" if repo_slug else f"`{sha}`"
        entry = f"- {subj} ({link})"
        if re.match(r"^(feat|feature)(\(|:|\s)", s_low):
            groups["feat"].append(entry)
        elif re.match(r"^fix(\(|:|\s)", s_low) or "fix " in s_low or "修复" in subj:
            groups["fix"].append(entry)
        elif re.match(r"^perf(\(|:|\s)", s_low) or "optimiz" in s_low or "性能" in subj:
            groups["perf"].append(entry)
        elif re.match(r"^(build|ci|chore|docs|refactor)(\(|:|\s)", s_low):
            groups["build"].append(entry)
        else:
            groups["other"].append(entry)

    sections = []
    for key, title in [
        ("feat", "### Features / 新特性"),
        ("fix", "### Bug Fixes / 问题修复"),
        ("perf", "### Performance / 性能优化"),
        ("build", "### Build, CI & Maintenance / 构建与维护"),
        ("other", "### Other Changes / 其他变更"),
    ]:
        if groups[key]:
            sections.append(title + "\n" + "\n".join(groups[key]))
    if not sections:
        sections.append("- Initial multi-version release.")

    compare_line = ""
    if prev_tag and repo_slug:
        compare_line = f"**Full Changelog**: https://github.com/{repo_slug}/compare/{prev_tag}...{current_tag}"
    elif repo_slug:
        compare_line = f"**Commits**: https://github.com/{repo_slug}/commits/{current_tag}"
    return "\n\n".join(sections), compare_line


def write_release_notes(out_path: Path, mod_version: str, audits: list[JarAudit]) -> None:
    repo_slug = os.environ.get("GITHUB_REPOSITORY", "")
    tag_name = f"v{mod_version}"
    rows = []
    for item in audits:
        size_kib = item.size_bytes / 1024.0
        java_desc = "Java 21 (`major 65`)" if item.max_major == 65 else "Java 25 (`major 69`)"
        rows.append(
            f"| {item.covers_label} | `{item.path.name}` | {size_kib:.1f} KiB | "
            f"{item.loader_desc} / {java_desc} | `{item.sha256[:16]}...` |"
        )
    changelog_md, compare_line = collect_changelog(tag_name, repo_slug)
    notes = f"""# Kaleidoscope Client Enhanced `{tag_name}`

## 运行环境 / Compatibility
- **支持版本**: 无缝覆盖 Minecraft `1.21`–`26.3` 全部 **17 个官方正式版**（10 个独立版本 JAR：`1.21`–`1.21.1`、`1.21.2`–`1.21.3`、`1.21.4`、`1.21.5`、`1.21.6`–`1.21.8`、`1.21.9`–`1.21.10`、`1.21.11`、`26.1`–`26.1.2`、`26.2`、`26.3`，Fabric 客户端，**零 Fabric API 依赖**）
- **服务端兼容**: 适配 `v26.12.12+` 全系列森罗物语插件；采用独立通道按需协商，**客户端与服务端小版本号无需严格一致**，旧版客户端（`v26.12.12+`）仍可安全连接新版服务端（仅不启用后续新增的单项预测通道）。
- **替代说明**: 安装前请移除旧版 `KaleidoscopeTundraPrediction`。
- **Jade（可选）**: 注视信息可并入 Jade。没有安装 Jade、未显示该目标或关闭 `blockHudUseJade` 时，保留独立卡片。
- **配置文件**: `config/kaleidoscope_client_enhanced.json`（支持 `F3+T` 热重载）

## 发布产物 / Artifacts
| MC 版本 | 文件 | 大小 | 运行要求 | SHA-256 (前 16 位) |
| --- | --- | ---: | --- | --- |
{chr(10).join(rows)}

完整校验值见附件 `SHA256SUMS.txt`。

## 变更日志 / Changelog
{changelog_md}

{compare_line}
"""
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(notes.strip() + "\n", encoding="utf-8")
    print(f"Generated release notes: {out_path}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Verify all 10 KaleidoscopeClientEnhanced JARs.")
    parser.add_argument("--libs", type=Path, default=Path("build/libs"), help="Directory containing built JARs.")
    parser.add_argument("--version", default=None, help="Expected mod version (auto-detected if omitted).")
    parser.add_argument("--sha256-out", type=Path, default=None, help="Optional path to write SHA256SUMS.txt.")
    parser.add_argument("--release-notes-out", type=Path, default=None, help="Optional path to write release notes.")
    parser.add_argument("--cache-dir", type=Path, default=Path("build/mc-audit"))
    parser.add_argument("--strict", action="store_true", help="Require all 17 clients (automatic in CI).")
    parser.add_argument("--download", action="store_true", help="Fetch missing pinned audit inputs; implies --strict.")
    args = parser.parse_args()

    libs_dir = args.libs.resolve()
    if not libs_dir.is_dir():
        raise SystemExit(f"ERROR: libs directory does not exist: {libs_dir}")

    mod_version = detect_version(libs_dir, args.version)
    expected_names = {f"KaleidoscopeClientEnhanced-{mod_version}+mc{mc}.jar" for mc, *_ in EXPECTED_TARGETS}
    actual_names = {p.name for p in libs_dir.glob("*.jar")}
    if actual_names != expected_names:
        missing = sorted(expected_names - actual_names)
        extra = sorted(actual_names - expected_names)
        raise SystemExit(
            f"ERROR: exact {len(EXPECTED_TARGETS)} JARs mismatch in {libs_dir}\n  missing={missing}\n  extra={extra}"
        )

    audits: list[JarAudit] = []
    for (
        mc_tag,
        expected_mc,
        expected_loader,
        expected_java,
        max_major,
        require_refmap,
        covers_label,
        loader_desc,
    ) in EXPECTED_TARGETS:
        jar_path = libs_dir / f"KaleidoscopeClientEnhanced-{mod_version}+mc{mc_tag}.jar"
        audits.append(
            audit_jar(
                jar_path=jar_path,
                mod_version=mod_version,
                mc_tag=mc_tag,
                expected_mc=expected_mc,
                expected_loader=expected_loader,
                expected_java=expected_java,
                max_allowed_major=max_major,
                require_refmap=require_refmap,
                covers_label=covers_label,
                loader_desc=loader_desc,
            )
        )

    ci = any(os.getenv(key, "").lower() in ("true", "1") for key in ("CI", "GITHUB_ACTIONS"))
    verify_releases(audits, args.cache_dir, ci or args.strict or args.download, args.download)

    if args.sha256_out is not None:
        args.sha256_out.parent.mkdir(parents=True, exist_ok=True)
        sha_lines = [f"{a.sha256}  {a.path.name}" for a in audits]
        args.sha256_out.write_text("\n".join(sha_lines) + "\n", encoding="utf-8")
        print(f"Generated checksums: {args.sha256_out}")

    if args.release_notes_out is not None:
        write_release_notes(args.release_notes_out, mod_version, audits)

    print(f"ALL {len(EXPECTED_TARGETS)} CLIENT PACKAGE CHECKS PASSED (version={mod_version})")


if __name__ == "__main__":
    main()
