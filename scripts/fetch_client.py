#!/usr/bin/env python3
"""下载 Minecraft 26.2 客户端运行需要的文件：client.jar、库、linux natives、资源对象。

用法: python3 scripts/fetch_client.py [--out <目录>] [--version 26.2] [--no-assets]
默认输出到 <仓库>/.work/mc262/client。只使用 Python 标准库。
"""
import argparse
import concurrent.futures
import hashlib
import json
import os
import shutil
import sys
import time
import urllib.request
import zipfile

MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
RESOURCES = "https://resources.download.minecraft.net"


def get_json(url):
    with urllib.request.urlopen(url, timeout=60) as r:
        return json.load(r)


def sha1_of(path):
    h = hashlib.sha1()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def ok(path, sha1=None, size=None):
    if not os.path.isfile(path):
        return False
    if size is not None and os.path.getsize(path) != size:
        return False
    if sha1 is not None and sha1_of(path) != sha1:
        return False
    return True


def download(url, dest, sha1=None, size=None, retries=5):
    if ok(dest, sha1, size):
        return False
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    tmp = dest + ".part"
    last = None
    for attempt in range(retries):
        try:
            with urllib.request.urlopen(url, timeout=120) as r, open(tmp, "wb") as f:
                shutil.copyfileobj(r, f, 1 << 20)
            if size is not None and os.path.getsize(tmp) != size:
                raise IOError("大小不对")
            if sha1 is not None and sha1_of(tmp) != sha1:
                raise IOError("sha1 不对")
            os.replace(tmp, dest)
            return True
        except Exception as e:  # 重试
            last = e
            time.sleep(1.0 * (attempt + 1))
    raise IOError("下载失败 " + url + ": " + str(last))


def rules_allow(lib):
    rules = lib.get("rules")
    if not rules:
        return True
    allow = False
    for r in rules:
        osname = (r.get("os") or {}).get("name")
        if r.get("action") == "allow" and osname in (None, "linux"):
            allow = True
        elif r.get("action") == "disallow" and osname == "linux":
            allow = False
    return allow


def run_tasks(tasks, workers, label):
    done = 0
    total = len(tasks)
    with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as pool:
        futs = [pool.submit(download, url, dest, sha1, size) for url, dest, sha1, size in tasks]
        for f in concurrent.futures.as_completed(futs):
            f.result()
            done += 1
            if done % 400 == 0 or done == total:
                print(f"[{label}] {done}/{total}", flush=True)


def main():
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=os.path.join(root, ".work", "mc262", "client"))
    ap.add_argument("--version", default="26.2")
    ap.add_argument("--no-assets", action="store_true")
    args = ap.parse_args()
    out = os.path.abspath(args.out)
    os.makedirs(out, exist_ok=True)

    manifest = get_json(MANIFEST)
    ver = [v for v in manifest["versions"] if v["id"] == args.version]
    if not ver:
        print("版本清单里没有 " + args.version, file=sys.stderr)
        sys.exit(1)
    info = get_json(ver[0]["url"])
    with open(os.path.join(out, args.version + ".json"), "w", encoding="utf-8") as f:
        json.dump(info, f, ensure_ascii=False, indent=1)

    tasks = []
    client = info["downloads"]["client"]
    tasks.append((client["url"], os.path.join(out, "client.jar"), client["sha1"], client["size"]))
    libs = [l for l in info["libraries"] if rules_allow(l)]
    native_jars = []
    for l in libs:
        art = l["downloads"]["artifact"]
        dest = os.path.join(out, "libraries", art["path"])
        tasks.append((art["url"], dest, art["sha1"], art["size"]))
        if ":natives-linux" in l["name"]:
            native_jars.append(dest)
    print(f"下载 client.jar + {len(libs)} 个库（其中 {len(native_jars)} 个 natives-linux）...", flush=True)
    run_tasks(tasks, 8, "库")

    natdir = os.path.join(out, "natives", "java")
    os.makedirs(natdir, exist_ok=True)
    for sub in ("lwjgl", "jna", "netty"):
        os.makedirs(os.path.join(out, "natives", sub), exist_ok=True)
    for jar in native_jars:
        with zipfile.ZipFile(jar) as z:
            for name in z.namelist():
                if name.endswith(".so"):
                    data = z.read(name)
                    target = os.path.join(natdir, os.path.basename(name))
                    if not os.path.exists(target) or os.path.getsize(target) != len(data):
                        with open(target, "wb") as f:
                            f.write(data)
        # 也在原位置保留 jar，方便排查
    print("natives 已解压到", natdir)

    if not args.no_assets:
        ai = info["assetIndex"]
        idx = os.path.join(out, "assets", "indexes", ai["id"] + ".json")
        download(ai["url"], idx, ai["sha1"], ai["size"])
        with open(idx, encoding="utf-8") as f:
            index = json.load(f)
        objs = index["objects"]
        tasks = []
        for name, o in objs.items():
            h = o["hash"]
            tasks.append((f"{RESOURCES}/{h[:2]}/{h}", os.path.join(out, "assets", "objects", h[:2], h), h, o["size"]))
        print(f"下载 {len(objs)} 个资源对象（约 {sum(o["size"] for o in objs.values()) / 1048576:.0f} MB）...", flush=True)
        run_tasks(tasks, 16, "资源")

    cp = [os.path.join(out, "client.jar")] + [os.path.join(out, "libraries", l["downloads"]["artifact"]["path"]) for l in libs]
    with open(os.path.join(out, "classpath.txt"), "w", encoding="utf-8") as f:
        f.write("\n".join(cp) + "\n")
    print("完成。输出目录:", out)


if __name__ == "__main__":
    main()
