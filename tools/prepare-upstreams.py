#!/usr/bin/env python3
"""从各自版本的公开 Release Maven ZIP 准备本仓依赖。"""
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import sys
from urllib.error import HTTPError, URLError
from urllib.parse import quote
from urllib.request import Request, urlopen
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
UPSTREAMS = (
    ("core", "QuanhuZeYu/Qz-UILib-Core"),
    ("platform", "QuanhuZeYu/Qz-UILib-Platform"),
    ("minecraft", "QuanhuZeYu/Qz-UILib"),
)


def gradle_properties():
    return dict(re.findall(r"^([^#\s=]+)\s*=\s*(.*)$", (ROOT / "gradle.properties").read_text(encoding="utf-8"), re.M))


def versions():
    properties = gradle_properties()
    fallback = properties.get("uilibDependencyVersion") or properties.get("uilibVersion") or "5.0.0-beta5"
    selected = {}
    for component, property_name, environment_name in (
        ("core", "uilibCoreVersion", "UILIB_CORE_VERSION"),
        ("platform", "uilibPlatformVersion", "UILIB_PLATFORM_VERSION"),
        ("minecraft", "uilibHostVersion", "UILIB_HOST_VERSION"),
    ):
        value = (os.environ.get(environment_name) or properties.get(property_name) or fallback).strip()
        if not re.fullmatch(r"\d+\.\d+\.\d+(?:-[0-9A-Za-z][0-9A-Za-z.-]*)?", value):
            raise ValueError(property_name + " 不是精确发布版本：" + value)
        selected[component] = value
    return selected


def dependency_group(selected_version):
    return "asia.quanhuzeyu.uilib" if int(selected_version.split(".")[0]) >= 5 else "club.heiqi.uilib"


def groups(selected_versions):
    properties = gradle_properties()
    fallback = os.environ.get("UILIB_GROUP") or properties.get("uilibGroup")
    selected = {}
    for component, property_name, environment_name in (
        ("core", "uilibCoreGroup", "UILIB_CORE_GROUP"),
        ("platform", "uilibPlatformGroup", "UILIB_PLATFORM_GROUP"),
        ("minecraft", "uilibHostGroup", "UILIB_HOST_GROUP"),
    ):
        value = (os.environ.get(environment_name) or properties.get(property_name) or fallback or dependency_group(selected_versions[component])).strip()
        if not re.fullmatch(r"[A-Za-z0-9_]+(?:[.-][A-Za-z0-9_]+)*", value):
            raise ValueError(property_name + " 格式无效：" + value)
        selected[component] = value
    return selected


def upstreams():
    selected = versions()
    selected_groups = groups(selected)
    return [{"component": component, "repo": repo, "tag": selected[component],
             "group": selected_groups[component],
             "asset": "qz-uilib-" + component + "-" + selected[component] + "-maven.zip"}
            for component, repo in UPSTREAMS]


def unpack(archive, destination, component, selected_version, selected_group=None):
    # 校验标准 Maven 布局与必需接口，跨上游路径冲突时报告错误。
    required = {
        "core": ("core:development-java8", "core-verification:"),
        "platform": ("gl-renderer:java8", "font-adapter:java8", "lwjgl2-adapter:java8", "lwjgl3-adapter:java8", "platform-verification:"),
        "minecraft": ("minecraft-host:development-java8",),
    }[component]
    prefix = (selected_group or dependency_group(selected_version)).replace(".", "/") + "/"
    group_depth = len(PurePosixPath(prefix).parts)
    with ZipFile(archive) as source:
        for entry in source.infolist():
            name = entry.filename
            path = PurePosixPath(name)
            if path.is_absolute() or ".." in path.parts or "\\" in name or ":" in name:
                raise ValueError("Maven ZIP 含无效路径：" + name)
            if entry.is_dir():
                continue
            if not name.startswith(prefix) or len(path.parts) not in (group_depth + 2, group_depth + 3):
                raise ValueError("Maven ZIP 不是标准仓库布局：" + name)
            if (destination / name).exists():
                raise ValueError("Maven ZIP 覆盖其他上游的文件：" + name)
            if component == "minecraft" and path.parts[group_depth] != "minecraft-host":
                raise ValueError("Minecraft ZIP 夹带其他模块：" + name)
            if len(path.parts) == group_depth + 3 and path.parts[group_depth + 1] != selected_version:
                raise ValueError("Maven ZIP 含其他版本：" + name)
        names = set(source.namelist())
        for coordinate in required:
            module, classifier = coordinate.split(":")
            base = prefix + module + "/" + selected_version + "/" + module + "-" + selected_version
            jar = base + ("-" + classifier if classifier else "") + ".jar"
            if jar not in names or base + ".pom" not in names:
                raise ValueError("Maven ZIP 缺少正式接口或 POM：" + coordinate + ":" + selected_version)
        source.extractall(destination)


def main():
    releases = upstreams()
    if sys.argv[1:] == ["--describe"]:
        print(json.dumps(releases, ensure_ascii=False))
        return
    if sys.argv[1:]:
        raise ValueError("用法：prepare-upstreams.py [--describe]")
    directory = ROOT / "build" / "ci"
    downloads = directory / "downloads"
    repository = directory / "maven"
    downloads.mkdir(parents=True, exist_ok=True)
    # 下载、解包与校验成功后替换 CI Maven 目录，准备阶段失败时保留原仓库。
    staging = directory / "maven.pending"
    if staging.exists():
        shutil.rmtree(staging)
    staging.mkdir()
    evidence = []
    try:
        for release in releases:
            component = release["component"]
            repo = release["repo"]
            selected_version = release["tag"]
            asset = release["asset"]
            url = "https://github.com/" + repo + "/releases/download/" + quote(selected_version) + "/" + asset
            archive = downloads / asset
            print("下载 " + repo + " tag=" + selected_version + " asset=" + asset, flush=True)
            try:
                with urlopen(Request(url, headers={"User-Agent": "Qz-UILib-Compat-CI"}), timeout=120) as response, archive.open("wb") as output:
                    shutil.copyfileobj(response, output)
            except (HTTPError, URLError, TimeoutError) as error:
                raise RuntimeError("无法获取 " + url + "；请先依序发布 Core → Platform → Minecraft → Compat。" + str(error)) from error
            unpack(archive, staging, component, selected_version, release["group"])
            evidence.append({"repo": repo, "tag": selected_version, "asset": asset, "url": url,
                             "group": release["group"],
                             "sha256": hashlib.sha256(archive.read_bytes()).hexdigest()})
        if repository.exists():
            shutil.rmtree(repository)
        staging.rename(repository)
        (directory / "upstreams.json").write_text(json.dumps(evidence, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print("独立 Maven 仓库已准备：" + str(repository))
    finally:
        if staging.exists():
            shutil.rmtree(staging)


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, RuntimeError) as error:
        print("上游依赖准备失败：" + str(error), file=sys.stderr)
        sys.exit(1)
