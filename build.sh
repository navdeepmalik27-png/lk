#!/bin/bash
set -euo pipefail
bt=${BT:-bt/android-16}
mkdir -p framework classes-tab dex-tab
if [ ! -e tab/AndroidManifest.xml ]; then java -jar apktool.jar d -p framework -s original.apk -o tab; fi
if [ ! -e raw/apktool.yml ]; then java -jar apktool.jar d -p framework -r original.apk -o raw; fi
python3 kit/hooks.py
java -jar apktool.jar b -p framework raw -o hooked.apk
python3 kit/manifest.py
"$bt/aapt2" link -o man.apk -I android.jar -I original.apk --manifest AndroidManifest.xml --version-code 231 --version-name 3.30.1-tab --min-sdk-version 26 --target-sdk-version 36
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -cp android.jar -d classes-tab kit/Overview.java
"$bt/d8" --lib android.jar --min-api 26 --output dex-tab $(find classes-tab -name '*.class')
python3 kit/assemble.py
"$bt/zipalign" -f 4 unsigned.apk aligned.apk
if [ ! -e tab.jks ]; then
  keytool -genkeypair -alias tab -keyalg RSA -keysize 3072 -validity 10000 -keystore tab.jks -storepass:env TAB_PASS -dname "CN=KISS Tab local test"
fi
"$bt/apksigner" sign --ks tab.jks --ks-pass env:TAB_PASS --out KISS-Tab.apk aligned.apk
"$bt/apksigner" verify --verbose --print-certs KISS-Tab.apk
"$bt/zipalign" -c 4 KISS-Tab.apk
