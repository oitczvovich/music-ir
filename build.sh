#!/bin/bash
set -eu
cd "$(dirname "$0")"
S=$HOME/.cache/ir-sdk
export PATH="$S/android-15:$PATH"
python3 generate.py
python3 test.py
python3 -m unittest test_quick_layout
mkdir -p out
work=$(mktemp -d out/build.XXXXXXXX)
trap 'rm -rf -- "$work"' EXIT
mkdir -p "$work/classes" "$work/tests"
javac --release 8 -d "$work/tests" Rows.java RowsTest.java Targets.java TargetsTest.java VolumeHold.java VolumeHoldTest.java RemotePolicy.java RemotePolicyTest.java Catalog.java CatalogTest.java PanelData.java QuickKeys.java QuickKeysTest.java PanelDataTest.java
java -ea -cp "$work/tests" local.music.irtest.QuickKeysTest
java -ea -cp "$work/tests" local.music.irtest.PanelDataTest
java -ea -cp "$work/tests" local.music.irtest.CatalogTest
java -ea -cp "$work/tests" local.music.irtest.RemotePolicyTest
java -ea -cp "$work/tests" local.music.irtest.VolumeHoldTest
java -ea -cp "$work/tests" local.music.irtest.TargetsTest
java -ea -cp "$work/tests" local.music.irtest.RowsTest
javac --release 8 -encoding UTF-8 -cp "$S/android.jar" -d "$work/classes" Main.java Learn.java Rows.java Targets.java VolumeHold.java PlayerPanel.java PlayerService.java RemotePolicy.java SessionAccess.java AimpLibrary.java Catalog.java RemoteLayout.java PanelData.java QuickRemote.java QuickKeys.java
d8 --min-api 26 --lib "$S/android.jar" --output "$work" "$work/classes"/local/music/irtest/*.class
python3 -m unittest test_icon
aapt2 compile --dir res -o "$work/res.zip"
aapt2 link -I "$S/android.jar" --manifest AndroidManifest.xml -A assets -o "$work/base.apk" "$work/res.zip"
(cd "$work"; zip -q base.apk classes.dex; zipalign -f 4 base.apk aligned.apk)
umask 077
D=$HOME/.local/share/ir-test-signing
mkdir -p "$D"
if [ ! -f "$D/test.p12" ]; then
 openssl rand -hex 24 > "$D/pass"
 keytool -genkeypair -keystore "$D/test.p12" -storepass:file "$D/pass" -alias music -keyalg RSA -keysize 2048 -validity 3650 -dname CN=MusicIR
fi
apksigner sign --ks "$D/test.p12" --ks-pass file:"$D/pass" --out MusicIR.apk "$work/aligned.apk"
apksigner verify --verbose MusicIR.apk
