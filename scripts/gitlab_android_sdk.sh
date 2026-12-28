#!/usr/bin/env bash
set -euo pipefail
: "${ANDROID_HOME:?ANDROID_HOME gerekli}"
mkdir -p "$ANDROID_HOME/cmdline-tools"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
if [[ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]]; then
  TMP_SDK=$(mktemp -d)
  trap 'rm -rf "$TMP_SDK"' EXIT
  python3 - "$TMP_SDK/sdk.zip" <<'PY'
import hashlib, os, re, sys, urllib.request, xml.etree.ElementTree as ET
base = "https://dl.google.com/android/repository/"
root = ET.fromstring(urllib.request.urlopen(base+"repository2-3.xml",timeout=60).read())
def tag(e): return e.tag.rsplit("}",1)[-1]
def child(e,name):
    return next((x for x in e if tag(x)==name),None)
package = next(e for e in root if tag(e)=="remotePackage" and e.attrib.get("path")=="cmdline-tools;20.0")
archives = child(package,"archives")
archive = next(e for e in archives if child(e,"host-os") is not None and child(e,"host-os").text=="linux")
complete = child(archive,"complete")
url = child(complete,"url").text
checksum = child(complete,"checksum")
expected = checksum.text.strip().lower()
algorithm = checksum.attrib.get("type", "sha1" if len(expected)==40 else "sha256").replace("-","").lower()
assert algorithm in ("sha1","sha256") and re.fullmatch(r"commandlinetools-linux[-_][0-9]+_latest\.zip", url) is not None
target = sys.argv[1]
h=hashlib.new(algorithm)
with urllib.request.urlopen(base+url,timeout=90) as response, open(target,"wb") as output:
    while True:
        block=response.read(1024*1024)
        if not block:break
        h.update(block);output.write(block)
assert h.hexdigest()==expected, "Android SDK checksum mismatch"
assert os.path.getsize(target)==int(child(complete,"size").text), "Android SDK size mismatch"
print("Google Android SDK command-line tools verified")
PY
  unzip -q "$TMP_SDK/sdk.zip" -d "$TMP_SDK"
  mv "$TMP_SDK/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
fi
SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
# Disable pipefail just for yes: sdkmanager closes stdin after all accepted terms.
set +o pipefail
yes | "$SDKMANAGER" --sdk_root="$ANDROID_HOME" --licenses >/dev/null
set -o pipefail
"$SDKMANAGER" --sdk_root="$ANDROID_HOME" "platform-tools" "platforms;android-36" "build-tools;35.0.0" "build-tools;36.0.0"
