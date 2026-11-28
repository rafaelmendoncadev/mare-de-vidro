#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
sdk=${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}
tools="$sdk/build-tools/${ANDROID_BUILD_TOOLS:-35.0.0}"
platform="$sdk/platforms/android-36/android.jar"
java_bin=${JAVA_HOME:+$JAVA_HOME/bin/}
export PATH="${java_bin:+$java_bin:}$PATH"
if [[ ! -x "$tools/aapt2" || ! -f "$platform" ]]; then
    printf '%s\n' 'Instale Android SDK Platform 36 e Build-Tools 35.0.0 e defina ANDROID_SDK_ROOT.' >&2
    exit 1
fi

sign_dir=${MARE_SIGNING_DIR:-${XDG_DATA_HOME:-$HOME/.local/share}/mare-de-vidro/signing}
keystore="$sign_dir/mare-de-vidro.p12"
password="$sign_dir/password"
mkdir -p -m 700 "$sign_dir"
if [[ ! -e "$keystore" && ! -e "$password" ]]; then
    (
        umask 077
        od -An -N32 -tx1 /dev/urandom | tr -d ' \n' > "$password"
        keytool -genkeypair -keystore "$keystore" -storetype PKCS12 -storepass:file "$password" \
            -alias mare-de-vidro -keyalg RSA -keysize 3072 -validity 10950 \
            -dname 'CN=Mare de Vidro, O=Mare de Vidro, C=BR'
    )
elif [[ ! -r "$keystore" || ! -r "$password" ]]; then
    printf '%s\n' 'O par de assinatura está incompleto. Restaure a chave e a senha correspondentes.' >&2
    exit 1
fi

mkdir -p build dist
staging=$(mktemp -d "$PWD/build/apk.XXXXXXXX")
trap 'python3 -c "import shutil, sys; shutil.rmtree(sys.argv[1])" "$staging"' EXIT
mkdir "$staging/classes" "$staging/dex"
"$tools/aapt2" compile --dir app/src/main/res -o "$staging/resources.zip"
"$tools/aapt2" link -I "$platform" --manifest app/src/main/AndroidManifest.xml \
    -o "$staging/unsigned.apk" "$staging/resources.zip"
mapfile -d '' sources < <(find app/src/main/java -name '*.java' -print0)
javac -encoding UTF-8 -source 11 -target 11 -Xlint:-options -classpath "$platform" -d "$staging/classes" "${sources[@]}"
jar --create --file "$staging/classes.jar" -C "$staging/classes" .
"$tools/d8" --release --min-api 24 --lib "$platform" --output "$staging/dex" "$staging/classes.jar"
zip -qj "$staging/unsigned.apk" "$staging/dex/classes.dex"
"$tools/zipalign" -f 4 "$staging/unsigned.apk" "$staging/aligned.apk"
"$tools/apksigner" sign --ks "$keystore" --ks-key-alias mare-de-vidro --ks-pass "file:$password" \
    --v4-signing-enabled false --out "$staging/mare-de-vidro.apk" "$staging/aligned.apk"
"$tools/apksigner" verify --print-certs "$staging/mare-de-vidro.apk"
mv -f "$staging/mare-de-vidro.apk" dist/mare-de-vidro.apk
printf 'APK %s/dist/mare-de-vidro.apk\n' "$PWD"
