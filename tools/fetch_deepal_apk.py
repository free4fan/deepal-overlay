#!/usr/bin/env python3
"""Self-service: find and download the current official Deepal APK.

Pipeline (no user-provided URL needed):
  1. GET  https://deepal.com.cn/app-download  (mobile UA) -> env.js path
  2. GET  https://deepal.com.cn/<deployDir>/env.js -> api host + iosAppUrl
  3. POST {host}version/appapi/v1/grayRelease/findLastVersion
         body {"appCodes":["deepal_iOS","deepal_android"]}
       -> latest appVersion + official APK url (files.deepal.com.cn)
  4. optional --download OUT: fetch the APK, print md5.

Verified 12-21: returns exactly the user-provided v1.10.7/1919 URL
(md5 2848589c8d4386efba53bea8530b8b5a = store listing).

Usage:
  python3 tools/fetch_deepal_apk.py                # just show version+url
  python3 tools/fetch_deepal_apk.py --download /tmp/opencode/deepal_new.apk
"""
import argparse
import hashlib
import json
import re
import sys
import urllib.request

MOBILE_UA = ("Mozilla/5.0 (Linux; Android 14; Pixel 9 Pro) AppleWebKit/537.36 "
             "(KHTML, like Gecko) Chrome/141.0.0.0 Mobile Safari/537.36")
PAGE = "https://deepal.com.cn/app-download"
API_PATH = "version/appapi/v1/grayRelease/findLastVersion"
APP_CODES = {"deepal_iOS", "deepal_android"}


def get(url, mobile=False, retries=3, timeout=30):
    last = None
    for attempt in range(1, retries + 1):
        req = urllib.request.Request(url, headers={
            "User-Agent": MOBILE_UA if mobile else "deepal-overlay-tools/1.0"})
        try:
            with urllib.request.urlopen(req, timeout=timeout) as r:
                return r.read()
        except Exception as e:  # network flakiness -> retry
            last = e
            if attempt < retries:
                import time
                time.sleep(3 * attempt)
    raise last


def md5hex(data):
    h = hashlib.md5()
    h.update(data)
    return h.hexdigest()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--download", metavar="OUT", help="save APK to OUT and print md5")
    args = ap.parse_args()

    # 1) page -> env.js path
    html = get(PAGE, mobile=True).decode("utf-8", "replace")
    m = re.search(r'src="([^"]+/env\.js)"', html)
    if not m:
        sys.exit("FATAL: env.js not found in app-download page")
    env_url = m.group(1) if m.group(1).startswith("http") else "https://deepal.com.cn" + m.group(1)
    env = get(env_url).decode("utf-8", "replace")

    # 2) env.js -> api host
    m = re.search(r'"host"\s*:\s*"([^"]+)"', env)
    if not m or not m.group(1):
        sys.exit("FATAL: api host not found in env.js")
    host = m.group(1).rstrip("/") + "/"
    ios_app_url = re.search(r'"iosAppUrl"\s*:\s*"([^"]+)"', env)

    # 3) findLastVersion
    body = json.dumps({"appCodes": sorted(APP_CODES)}).encode()
    req = urllib.request.Request(host + API_PATH, data=body, headers={
        "Content-Type": "application/json",
        "appType": "android",
        "fingerprint": "",
        "User-Agent": MOBILE_UA,
    })
    with urllib.request.urlopen(req, timeout=30) as r:
        resp = json.load(r)
    if not resp.get("success"):
        sys.exit(f"FATAL: API error: {resp.get('code')} {resp.get('message')}")

    # both platform entries share packageName deepal.com.cn.app; the android
    # slot is appType==1 with an .apk url. Last-match-wins would silently
    # grab a wrong artifact if the API ever doubles the slot -> fail loudly.
    data = resp.get("data") or {}
    android = None
    seen = []
    for plat, pkgs in data.items():
        for pkg, entries in (pkgs or {}).items():
            for e in (entries or []):
                rec = {
                    "version": e.get("appVersion"),
                    "url": e.get("url"),
                    "appName": e.get("appName"),
                    "platform": plat,
                    "pkg": pkg,
                }
                seen.append(rec)
                url = rec["url"] or ""
                if e.get("appType") == 1 and url.endswith(".apk"):
                    if android is not None:
                        sys.exit("FATAL: multiple android apk candidates: "
                                 + json.dumps(seen, ensure_ascii=False))
                    android = rec
    if not android:
        sys.exit(f"FATAL: no android apk in API response: {json.dumps(seen, ensure_ascii=False)}")

    print(f"version : {android['version']}")
    print(f"pkg     : {android['pkg']} ({android['appName']})")
    print(f"url     : {android['url']}")
    if ios_app_url:
        print(f"ios     : {ios_app_url.group(1)}")

    # 4) optional download
    if args.download:
        print("downloading ...", file=sys.stderr)
        data = get(android["url"], mobile=True, retries=3, timeout=600)
        with open(args.download, "wb") as f:
            f.write(data)
        print(f"saved   : {args.download} ({len(data)} bytes)")
        print(f"md5     : {md5hex(data)}")
        print("verify  : aapt2 dump badging <file> -> versionCode/versionName")


if __name__ == "__main__":
    main()
