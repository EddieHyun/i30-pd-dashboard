# ZXing 3.5.3 — QR 읽기 부분만

폰 앱 **QR로 가져오기**(`apps/seconddisplay/.../QrScan.java`, 커스텀 화면 2단계)가 쓴다. 인터넷·외부 서비스 없이 카메라 화면에서 QR 코드를 읽는다.

- 원본: Maven Central `com.google.zxing:core:3.5.3` 소스 jar (SHA-1 `e842d62431675510e2b2116bbc8f75a8b1f6d1ca`), https://github.com/zxing/zxing
- 라이선스: Apache License 2.0 (`LICENSE-apache-2.0.txt`), 각 파일 머리의 저작권 표기 그대로.
- 넣은 것: `QRCodeReader` · `PlanarYUVLuminanceSource` · `HybridBinarizer`가 닿는 파일 50개만, **고치지 않음**. 다른 바코드·인코더는 없음.
- 빌드: `scripts/build.py seconddisplay`의 `-sourcepath`로 닿는 클래스만 들어간다. 시험: `tests/LayoutQrTest.java`(웹 편집기의 QR → 이 코드로 읽기).
