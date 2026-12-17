#!/bin/zsh
# Сборка APK для отца: release + переподпись v1+v2+v3 (установщик Xiaomi HyperOS не ставит APK только с v2).
set -e
cd "$(dirname "$0")"
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
./gradlew -q -Dorg.gradle.java.home=$JAVA_HOME assembleRelease
BT=$(ls -d ~/Library/Android/sdk/build-tools/* | tail -1)
eval "$(python3 -c "
p=dict(l.strip().split('=',1) for l in open('keystore/keystore.properties') if '=' in l and not l.startswith('#'))
print('KS=keystore/'+p['storeFile'].split('/')[-1]+'; SP=\''+p['storePassword']+'\'; KA=\''+p['keyAlias']+'\'; KP=\''+p['keyPassword']+'\'')
")"
$BT/apksigner sign --ks "$KS" --ks-pass pass:"$SP" --ks-key-alias "$KA" --key-pass pass:"$KP" \
  --min-sdk-version 21 --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out ~/Desktop/Octavia.apk app/build/outputs/apk/release/app-release.apk
$BT/apksigner verify --min-sdk-version 21 ~/Desktop/Octavia.apk && echo "Готово: ~/Desktop/Octavia.apk (v1+v2+v3)"
