# 폰 앱 시험판 올리기 (phone-test)

폰 앱(seconddisplay)은 GitHub `sung9155/i30-pd-dashboard`의 prerelease `phone-test`에서 스스로 업데이트를 확인합니다.
앱은 `phone.json` 하나만 받고(시작 때·하루 한 번), `versionCode`가 자기보다 높을 때만 새 판으로 봅니다.

## 순서

1. `apps/seconddisplay/AndroidManifest.xml`의 `versionCode`를 1 올리고 `versionName`도 바꿈. 커밋.
2. 일반 빌드(`--test` 아님)를 지금까지와 같은 키(`~/.android/debug.keystore`, 인증서 SHA-256 `8d9968db…fdd2`)로 서명.
   다른 키면 폰이 덮어 설치를 거부합니다.

   ```sh
   BT=D:/Android/sdk/build-tools/34.0.0
   python -X utf8 scripts/build.py seconddisplay --java "$JAVA_HOME/bin/java" --android-jar D:/Android/sdk/platforms/android-34/android.jar \
     --aapt2 $BT/aapt2.exe --r8-jar $BT/lib/d8.jar --out build/phone-test --version-name "0.3-$(git rev-parse --short=8 HEAD)"
   cd build/phone-test && $BT/zipalign.exe -f 4 seconddisplay-UNSIGNED.apk aligned.apk
   $BT/apksigner.bat sign --ks ~/.android/debug.keystore --ks-pass pass:android --out seconddisplay.apk aligned.apk
   ```

3. `phone.json`을 만듦(값은 빌드한 APK에서):

   ```sh
   CODE=$($BT/aapt2.exe dump badging seconddisplay.apk | sed -n "s/.*versionCode='\([0-9]*\)' versionName='\([^']*\)'.*/\1/p")
   NAME=$($BT/aapt2.exe dump badging seconddisplay.apk | sed -n "s/.*versionName='\([^']*\)'.*/\1/p" | head -1)
   SHA=$(sha256sum seconddisplay.apk | cut -c1-64)
   printf '{"versionCode":%s,"versionName":"%s","sha256":"%s","apk":"seconddisplay.apk"}\n' "$CODE" "$NAME" "$SHA" > phone.json
   ```

4. 자산 두 개를 같이 교체(노트에도 커밋·sha256 한 줄):

   ```sh
   gh release upload phone-test seconddisplay.apk phone.json -R sung9155/i30-pd-dashboard --clobber
   ```

5. 받아서 확인: `releases/download/phone-test/seconddisplay.apk`의 sha256이 `phone.json`과 같은지.

## 규칙

- `phone-test`는 prerelease, latest 아님. 정식·test 릴리스는 건드리지 않음.
- APK를 먼저, `phone.json`을 같은 업로드에서 올림(앱은 json의 sha256과 다르면 받은 파일을 지움).
- `apk` 값은 파일 이름만(같은 릴리스 자산). 앱은 다른 주소를 받지 않습니다.
