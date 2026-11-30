# 내비 패치 — 실차 설치·복원 체크리스트

설정 → 내비 → **패치 설치**는 차 안에서 이 차의 순정 내비(`com.mnsoft.navi`, `/system/app/HKMC_Navi_ExSL.apk`+`.odex`)를 고쳐 업데이트로 설치합니다. `/system`은 건드리지 않고, 현대 코드는 저장소·APK에 들어 있지 않습니다(차의 파일로 차에서 만듦). 이 문서는 첫 실차 설치 전 확인, 내비 데이터 복원, 설치 시험 순서, 펌웨어 업데이트 전 할 일을 모았습니다.

## 1. 설치 전 확인 (읽기만)

에뮬레이터에서 시험한 순정 내비(V141, 빌드 `eng.vmadmin.20260114.084130`):

| 파일 | 크기 | sha256 |
|---|---|---|
| `HKMC_Navi_ExSL.apk` | 310,965 B | `05fabf25eedbabd203dd6ea82090c68ddcac1af900ae3da2dab5e3a624e7c317` |
| `HKMC_Navi_ExSL.odex` | 917,416 B | `bdf47a84720518696b0c5d4894c2c9378aea3b0ce4b68120d6deb31af067e581` |

우리 차 기록(2026-11-12 `dumpsys package`): 같은 빌드 번호, 내비 `timeStamp=2026-01-14 09:06:50`, versionCode 1, versionName 1505201417 — 에뮬레이터 이미지 속 파일 시각(2026-01-14 09:06)과 같음. **해시는 아직 차에서 재지 않음.**

차 연결 때(시동 켬, USB 디버깅 켬) adb가 되는 PC나 라즈베리파이에서 — 파일을 복사해 해시만 재고 지웁니다(차는 바뀌지 않음). 복사한 파일은 현대 코드이므로 올리거나 나누지 말고 지웁니다:

```
adb pull /system/app/HKMC_Navi_ExSL.apk && adb pull /system/app/HKMC_Navi_ExSL.odex && ls -l HKMC_Navi_ExSL.* && sha256sum HKMC_Navi_ExSL.*; rm -f HKMC_Navi_ExSL.*
adb shell "getprop ro.build.version.incremental; pm path com.mnsoft.navi; dumpsys package com.mnsoft.navi | grep -E 'userId=|versionCode'; ls -l /system/bin/amossu; echo \$EXTERNAL_STORAGE; df /data"
```

(Windows: `sha256sum` 대신 `certutil -hashfile HKMC_Navi_ExSL.odex SHA256`, `rm -f` 대신 `del`.)

- 해시가 위 표와 같으면: 에뮬레이터에서 확인한 것과 같은 패치가 만들어집니다.
- 다르면: 패처는 해시를 고정하지 않고, 감쌀 메서드 8개가 없으면 **설치 전에 멈춥니다**(Refused). 메서드가 있으면 설치는 되지만 에뮬레이터와 다른 코드이므로 결과를 보고 판단합니다.
- `pm path`가 `/system/app/…`이어야 순정 상태입니다(`/data/app/…`이면 이미 다른 업데이트가 있음 → 설정 칸에 '다른 업데이트').
- `/data` 여유는 내비 데이터 백업과 패치 APK(약 0.7 MB)·dalvik-cache(약 1 MB)만큼 있으면 됩니다.

## 2. 설치가 하는 일과 백업 위치

1. 루트 확인(순정 `/system/bin/amossu`, `LD_LIBRARY_PATH` 붙여 실행).
2. **내비 데이터 백업**: `/data/data/com.mnsoft.navi` 전체를 `busybox tar -czf`로
   `<내부 저장소>/vndashboard/navi-data-YYYYMMDD-HHMMSS.tgz`에 저장. 내부 저장소 = 안드로이드 `Environment.getExternalStorageDirectory()`(위 명령의 `$EXTERNAL_STORAGE`, 보통 `/mnt/sdcard`). 설치할 때마다 새 파일이 생기며 자동으로 지우지 않습니다.
3. 별도 dalvikvm에서 순정 odex를 고침(실차 약 1분 반, 에뮬레이터 약 13분) → 플랫폼 시험 키로 서명 → `pm install -r`(내비가 한 번 다시 시작).
4. 서명한 패치를 계기판 앱 안(`files/navi-osd.apk`)에 보관. **콜드 부팅** 때 V141 패키지 검사가 같은 versionCode의 업데이트를 지우므로(메뉴 패치 11-13과 같은 원인), 부팅 3분 뒤 한 번 보관본을 다시 설치합니다 — 순정 apk·odex 해시가 보관본을 만들 때와 같을 때만. 다르면(펌웨어 업데이트) 보관본을 지우고 아무것도 안 합니다.

`pm uninstall com.mnsoft.navi`([원래대로])는 업데이트만 지우고 순정으로 돌아가며, versionCode가 같아서 **내비 데이터는 남습니다**(에뮬레이터 확인). 그래서 보통은 복원이 필요 없습니다. 복원은 내비 데이터가 깨졌거나 사라졌을 때만.

## 3. 내비 데이터 복원 (필요할 때만)

에뮬레이터(V141)에서 2026-11-30 시험: 백업 → `databases` 삭제·`cache` 변경 → 아래 절차 → 파일·소유자(uid 10021)·내용 원래대로, 내비 정상 기동.

**사전 점검**
- 정차, 시동 켬. 내비 안내 중이 아님.
- 복원할 백업 파일 이름 확인: `adb shell ls -l /mnt/sdcard/vndashboard/`
- 파일이 온전한지: `adb shell busybox tar -tzf /mnt/sdcard/vndashboard/<파일>.tgz` (목록이 나오고 오류가 없어야 함, 첫 줄 `com.mnsoft.navi/`)
- 내비 uid: `adb shell dumpsys package com.mnsoft.navi | grep userId=` (에뮬레이터 10021; 차 값으로 바꿔 씀)

**절차** — amossu는 인자를 `sh`에 그대로 넘기므로(한 덩어리 문자열은 파일 이름으로 받음) 스크립트 파일로 실행합니다. PC에서 `navi-restore.sh`를 이 내용으로 만들고:

```sh
# navi-restore.sh <backup.tgz> <navi uid>   (as root through amossu)
export LD_LIBRARY_PATH=/vendor/lib:/system/lib
P=com.mnsoft.navi; B=$1; U=$2
[ -f "$B" ] && [ -n "$U" ] || { echo "usage: navi-restore.sh backup.tgz uid"; exit 1; }
busybox tar -tzf "$B" >/dev/null || { echo "BAD ARCHIVE, nothing changed"; exit 1; }
am force-stop $P
busybox tar -czf /mnt/sdcard/vndashboard/navi-data-before-restore.tgz -C /data/data $P   # 지금 상태도 남김
for d in /data/data/$P/*; do [ "${d##*/}" = lib ] || rm -r "$d"; done                    # lib(링크)는 그대로
busybox tar -xzf "$B" -C /data/data || { echo "EXTRACT FAILED"; exit 1; }
for d in /data/data/$P/*; do [ "${d##*/}" = lib ] || busybox chown -R $U:$U "$d"; done
busybox chown $U:$U /data/data/$P
ls -ln /data/data/$P; echo RESTORED
```

```
adb push navi-restore.sh /data/local/tmp/
adb shell /system/bin/amossu /data/local/tmp/navi-restore.sh /mnt/sdcard/vndashboard/<파일>.tgz <uid>
adb shell rm /data/local/tmp/navi-restore.sh
```

그다음 내비를 열어 즐겨찾기·최근 목적지가 돌아왔는지 봅니다. 시동을 한 번 껐다 켜도 됩니다.

**실패 시**
- `BAD ARCHIVE`: 그 백업은 쓰지 말고 다른 날짜 파일로. 아무것도 바뀌지 않았습니다.
- `EXTRACT FAILED`(공간 부족 등): 방금 만든 `navi-data-before-restore.tgz`로 같은 절차를 다시 실행하면 복원 직전 상태로 돌아갑니다.
- 내비가 열리자마자 꺼짐: 소유자 확인 `ls -ln /data/data/com.mnsoft.navi` — `lib` 말고 전부 내비 uid여야 함. 아니면 위 `chown` 두 줄만 다시.
- 그래도 안 되면 `pm clear com.mnsoft.navi`(내비 데이터 초기화, 지도는 SD에 있으므로 남음; 즐겨찾기 등은 사라짐) — 마지막 수단.
- `lib` 링크 소유자가 0으로 바뀌는 것은 정상입니다(링크라 권한을 보지 않음).

## 4. 실차 설치 시험 순서

- [ ] 1절 해시 확인 결과 기록
- [ ] 정차·시동 켬·안내 중 아님, 무선 카플레이 동글은 뺌(포트 공유)
- [ ] 계기판 → 설정 → 내비: '설치 안 됨' 확인 → [패치 설치] → 확인
- [ ] 진행률이 끝까지 가고 '설치됨' (실패면 칸의 이유를 사진으로)
- [ ] `adb shell pm path com.mnsoft.navi`가 `/data/app/com.mnsoft.navi-1.apk`
- [ ] `vndashboard/navi-data-*.tgz`가 생겼는지 (`busybox tar -tzf`로 열리는지)
- [ ] 내비를 열어 지도·즐겨찾기 정상
- [ ] 계기판을 띄운 채 안내 주행 → 과속카메라 알림이 계기판 모양으로 뜨는지 (설정 → 내비 → 알림 끄면 순정대로 뜨는지도)
- [ ] 계기판을 뒤로 보내면 순정 알림이 뜨는지
- [ ] 시동 끄고(완전히) 다시 켬 → 3분 안팎 뒤 설정 → 내비가 다시 '설치됨'(`pm path`도 `/data/app`)
- [ ] [원래대로] → '설치 안 됨', `pm path`가 `/system/app`, 내비 즐겨찾기 그대로
- [ ] (원하면) 다시 [패치 설치]

## 5. 내비·펌웨어 업데이트 전 — 반드시 [원래대로]

- [ ] 펌웨어(내비) 업데이트 전에 계기판 → 설정 → 내비 → **[원래대로]**
- [ ] `adb shell pm path com.mnsoft.navi`가 `/system/app/…`인지 확인
- [ ] (시동 안내 건너뛰기 SystemUI 패치도 쓰고 있다면 그것도 `pm uninstall com.android.systemui`)
- [ ] 업데이트 뒤 계기판 → 설정 → 내비에서 상태 확인. 새 펌웨어에서 다시 쓰려면 [패치 설치]를 새로(보관본은 해시가 달라 자동으로 지워짐)

[원래대로]를 잊고 업데이트해도 새 순정 버전이 우선하고 보관본은 해시가 달라 다시 설치되지 않습니다. 다만 `/data/app`에 옛 패치 찌꺼기가 남을 수 있어 [원래대로]를 먼저 하는 것이 깔끔합니다.
