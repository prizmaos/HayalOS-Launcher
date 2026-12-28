#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
[[ "${CI_COMMIT_REF_PROTECTED:-}" == "true" && "${CI_COMMIT_BRANCH:-}" == "${CI_DEFAULT_BRANCH:-}" ]]
for secret in HAYALOS_KEYSTORE_BASE64 HAYALOS_STORE_PASSWORD HAYALOS_KEY_ALIAS HAYALOS_KEY_PASSWORD; do
  [[ -n "${!secret:-}" ]] || { echo "Eksik korumalı CI değişkeni: $secret"; exit 1; }
done
umask 077
KEYDIR=$(mktemp -d)
trap 'rm -rf "$KEYDIR"' EXIT
export HAYALOS_KEYSTORE_PATH="$KEYDIR/hayalos-release.jks"
printf '%s' "$HAYALOS_KEYSTORE_BASE64" | base64 --decode > "$HAYALOS_KEYSTORE_PATH"
unset HAYALOS_KEYSTORE_BASE64
EXPECTED=89ad589c3971e726de2d11501e6e68655df16c265fdde70c7f9b92d662db8a3f
ACTUAL=$(keytool -exportcert -keystore "$HAYALOS_KEYSTORE_PATH" -alias "$HAYALOS_KEY_ALIAS" -storepass:env HAYALOS_STORE_PASSWORD | sha256sum | cut -d' ' -f1)
[[ "$ACTUAL" == "$EXPECTED" ]] || { echo "Önceki HayalOS imzası ile uyumsuz; derleme engellendi."; exit 1; }
export GITHUB_RUN_NUMBER="$((10000 + CI_PIPELINE_IID))"
bash gradlew --no-daemon --console=plain -PhayalAbiSplits=true :app:assembleRelease :ocrcomponent:assembleRelease :translationcomponent:assembleRelease :speechcomponent:assembleRelease :pdfcomponent:assembleRelease
mkdir -p release-candidates
TOOLS="$ANDROID_HOME/build-tools/36.0.0"
verify() {
  local apk="$1" package="$2" report
  report=$("$TOOLS/apksigner" verify --min-sdk-version 23 --verbose --print-certs "$apk")
  grep -Fq 'Verified using v1 scheme (JAR signing): true' <<< "$report"
  grep -Fq 'Verified using v2 scheme (APK Signature Scheme v2): true' <<< "$report"
  [[ "$(awk -F': ' '/certificate SHA-256 digest:/ {print tolower($NF)}' <<< "$report" | sort -u)" == "$EXPECTED" ]]
  "$TOOLS/zipalign" -c 4 "$apk"
  "$TOOLS/aapt" dump badging "$apk" | grep -F "package: name='$package'" >/dev/null
}
for abi in universal arm64-v8a armeabi-v7a x86 x86_64; do
  apk="app/build/outputs/apk/release/app-$abi-release.apk"
  verify "$apk" com.hayalos.launcher
  suffix="-$abi"
  [[ "$abi" != universal ]] || suffix=""
  cp "$apk" "release-candidates/HayalOS-4.4.0-ci.$GITHUB_RUN_NUMBER$suffix.apk"
done
for mod in ocr translation speech pdf; do
  apk="${mod}component/build/outputs/apk/release/${mod}component-release.apk"
  verify "$apk" "com.hayalos.launcher.component.$mod"
  cp "$apk" "release-candidates/HayalOS-$mod.apk"
done
cp app/build/outputs/mapping/release/mapping.txt release-candidates/
( cd release-candidates && sha256sum *.apk > SHA256SUMS.txt )
echo 'İmzalı aday APK; Android TV ve Android 13 çalışma zamanı doğrulaması yapılmadan yayınlanmaz.'
