#!/bin/bash
# Builds Sift.apk on Ubuntu 24 (root), no Android Studio or Gradle. Run: bash build.sh
set -e
cd "$(dirname "$0")"
apt-get update -qq && apt-get install -y -qq aapt apksigner zipalign dalvik-exchange default-jdk-headless zip unzip curl >/dev/null
rm -rf build && mkdir -p build/cls build/pkg/lib
curl -sfL -o build/android.jar https://raw.githubusercontent.com/Sable/android-platforms/master/android-33/android.jar
curl -sfL -o build/k.zip https://github.com/JetBrains/kotlin/releases/download/v2.0.21/kotlin-compiler-2.0.21.zip
unzip -qo build/k.zip -d build
mkdir -p assets/tessdata
for l in eng hin mar fra spa deu ita por rus ara chi_sim jpn kor ben tam tel guj kan mal pan urd; do
  [ -s assets/tessdata/$l.traineddata ] || curl -sfL -o assets/tessdata/$l.traineddata https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/$l.traineddata
done
javac -nowarn --release 8 -cp build/android.jar -d build/cls $(find tess-java stub -name '*.java')
build/kotlinc/bin/kotlinc src -cp build/android.jar:build/cls -d build/cls -jvm-target 1.8 -Xlambdas=class -Xsam-conversions=class -Xstring-concat=inline -nowarn
cp build/kotlinc/lib/kotlin-stdlib.jar build/
zip -qd build/kotlin-stdlib.jar 'META-INF/*'
dalvik-exchange --dex --min-sdk-version=26 --output=build/pkg/classes.dex build/cls build/kotlin-stdlib.jar
cp -r libs/arm64-v8a build/pkg/lib/
aapt package -f -M AndroidManifest.xml -S res -A assets -I build/android.jar -F build/u.apk
(cd build/pkg && zip -qr ../u.apk .)
zipalign -f 4 build/u.apk build/al.apk
# sift.keystore is NOT in the repo. Copy yours here to keep updating an installed app; otherwise a new one is made.
[ -f sift.keystore ] || keytool -genkeypair -keystore sift.keystore -storepass android -keypass android -alias sift -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Sift" >/dev/null 2>&1
apksigner sign --ks sift.keystore --ks-pass pass:android --out build/Sift.apk build/al.apk
apksigner verify build/Sift.apk && echo "Built build/Sift.apk"
