#!/bin/bash
set -eu
cd "$(dirname "$0")"
S=$HOME/.cache/ir-sdk
export PATH="$S/android-15:$PATH"
python3 generate.py
python3 test.py
mkdir -p out/classes out/tests
javac --release 8 -d out/tests Rows.java RowsTest.java Targets.java TargetsTest.java VolumeHold.java VolumeHoldTest.java
java -ea -cp out/tests local.music.irtest.VolumeHoldTest
java -ea -cp out/tests local.music.irtest.TargetsTest
java -ea -cp out/tests local.music.irtest.RowsTest
javac --release 8 -encoding UTF-8 -cp "$S/android.jar" -d out/classes Main.java Learn.java Rows.java Targets.java VolumeHold.java
d8 --min-api 26 --lib "$S/android.jar" --output out out/classes/local/music/irtest/*.class
aapt2 link -I "$S/android.jar" --manifest AndroidManifest.xml -A assets -o out/base.apk
(cd out; zip -q base.apk classes.dex; zipalign -f 4 base.apk aligned.apk)
umask 077
D=$HOME/.local/share/ir-test-signing
mkdir -p "$D"
if [ ! -f "$D/test.p12" ]; then
 openssl rand -hex 24 > "$D/pass"
 keytool -genkeypair -keystore "$D/test.p12" -storepass:file "$D/pass" -alias music -keyalg RSA -keysize 2048 -validity 3650 -dname CN=MusicIR
fi
apksigner sign --ks "$D/test.p12" --ks-pass file:"$D/pass" --out MusicIR.apk out/aligned.apk
apksigner verify --verbose MusicIR.apk
