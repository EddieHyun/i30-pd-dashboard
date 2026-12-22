# 설치 안내 3D 그림

`docs/install/guide3d.js`의 원본입니다. three.js 0.188.0(MIT)에서 쓰는 부분만 esbuild 0.28.2로 한 파일에 묶습니다. 외부 CDN은 쓰지 않습니다.

```
cd scripts/install_guide3d
npm ci
npm run build
```

- 모양은 모두 코드로 만든 것입니다. 받아 온 모델·사진·상표 그림은 없습니다.
- 3D가 안 되는 곳에서는 `docs/install/img/guide/*.webp`(이 3D를 찍은 그림)가 그대로 보입니다. 모양을 바꾸면 이 그림도 다시 찍습니다.
- 기기 고르기 · 진행 표시 · 누르기 연습은 `docs/install/guide.js`에 있습니다.
- "처음 쓰는 법" 체험은 `docs/install/first.js`(3D 없음), 그림 `docs/install/img/first/*.webp`는 앱의 그리기 코드로 만듭니다: `i30pd_port/app/preview/guide_preview.sh`의 PNG를 webp(품질 86)로 저장. 앱 화면 모양이 바뀌면 다시 만들고 `.hot` 자리도 맞춥니다.
- 움직이는 화면은 `docs/install/video.js`, 영상 `docs/install/video/`는 주행 기록을 앱의 그리기 코드에 넣어 만듭니다: `i30pd_port/app/preview/video_preview.sh <레포> <hscan 기록> <시작 초> <이음매 초> docs/install/video` (Roboto는 `PREVIEW_FONTS`). 100 km/h를 넘는 구간은 스크립트가 거절합니다.

## 치수의 근거

| 부분 | 근거 |
| --- | --- |
| USB-A 플러그 · 단자 | USB 2.0 규격 그림 6-7(암) · 6-9(수): 플러그 12.00 × 4.50 mm, 노출 11.75 mm, 구멍 12.50 × 5.12 mm |
| USB-C 플러그 · 단자 | USB Type-C 규격 R2.0 그림 3-1 · 3-3: 플러그 8.25 × 2.40 mm, 구멍 8.34 × 2.56 mm |
| 차 수납칸 | 국내 i30 PD N Line(좌핸들, 7단 DCT) 실내 사진과 비례를 맞춤. 가운데 칸은 왼쪽 USB-A, 오른쪽 AUX, 글자는 구멍 위(실차 확인 2026-12-22) |
| 화면 · 송풍구 · 공조 · 기어 | 같은 차 실내 사진의 비례. 화면은 8인치. 실측값은 아님 |
| 노트북 · 폰 · 젠더 · USB 메모리 | 특정 제품이 아닌 일반 모양 |
