# 시험용 바로가기 (adb 한 줄)

worker·개발자가 탭·좌표 없이 원하는 화면·상태로 가는 명령. **adb에서만** 받는다: 수신기가 보내는 쪽에 `android.permission.DUMP`를 요구해서 adb 셸·시스템 말고 다른 앱의 방송은 들어오지 않는다. 결과는 한 줄씩 logcat 태그 `I30TEST`.

```sh
adb logcat -c; adb logcat -s I30TEST     # 다른 창에서 결과 보기
```

## 차 앱 (계기판)

`adb shell am broadcast -f 32 -a com.veloster.dashboard.TEST --es c "<명령>"`

`-f 32`(멈춘 앱에도 보냄)는 설치 직후처럼 앱이 한 번도 안 뜬 때 필요하다. 한 번 뜬 뒤에는 없어도 된다. 명령에 빈칸이 있으면 셸 따옴표를 한 겹 더(`--es c "'screen 32 3'"`, adb shell이 한 번 벗김).

| 명령 | 하는 것 |
|---|---|
| `screen 32` · `screen 32 3` · `screen 레트로8종` | 화면 번호(또는 이름, 띄어쓰기 없이)를 연다. 셋째 값 = 모습·탭(`PitRenderer.look`, 레트로 8종·RPM 모습·정비 탭 등, 저장됨). 계기판이 없으면 띄운 뒤 연다 |
| `settings` · `settings 1` · `settings 화면옵션 9999` · `settings close` | 설정 화면(분류 번호 = `SettingsLayout.CATS` 순서: 0 화면 1 화면 옵션 2 플로팅 3 테마 … 11 진단), 셋째 값 = 아래로 내린 px(끝까지는 9999), 닫기 |
| `get` · `get screen_fx theme` | `pit_vehicle_ui` 값 읽기(키 없으면 전부). 시험 전에 읽어 두고 끝나면 `set`으로 되돌림 |
| `set screen_fx true` | 값 쓰기(지금 형식 그대로: 불·정수·소수·글자). 화면이 다시 읽는 값(`applySynced`)은 바로, 나머지는 `restart` 뒤 |
| `restart` | 앱 다시 시작(언어·소리처럼 시작 때만 읽는 값) |
| `launch` | 가짜 정지 출발 한 번(18초: 1.5초 브레이크 → 12초 풀가속 → 정지). 끝나면 `TEST launch done: 0-60 … 0-100 … 201 m …` 한 줄. 드래그·기록·풀가속(`DYNO …` 줄, tag `VehicleDash`)이 실제와 같은 계산으로 돈다. 계기판이나 플로팅이 켜져 있어야 함 |
| `music 가수\|제목\|초` | 지금 곡 정보(BT 곡처럼) |
| `nav TURN 270 300 [초]` | 내비 안내 줄(순정 클러스터 덤프와 같은 모양, 기본 30초). 형식 이름의 빈칸은 `_`(`U_TURN`) |
| `dump` | `TEST state app …, screen N look L[, settings K], draw X ms last Y ms, F frames, engine …, … km/h, theme …, screen_fx …, float …` |

예: 화면 10개 캡처

```sh
for s in 0 1 2 3 8 11 18 25 32 34; do adb shell am broadcast -a com.veloster.dashboard.TEST --es c "'screen $s'" >/dev/null; sleep 1.5; adb exec-out screencap -p > s$s.png; done
```

**안전**: 실제 차속이 0보다 크면 `screen`·`settings`(주행 중 화면 전환 금지, ENGINE_UI_RULES 4-2)와 가짜 값(`launch`·`music`·`nav`)을 거절하고 `TEST refused …` 줄만 남긴다. 실제 hscan이 들어오는 중(정차 포함)에도 가짜 값은 거절(실제 값과 섞이지 않게). 가짜 출발은 기록실에 실제 기록처럼 남으니 차에서는 쓰지 않는다. 데이터 요청 주기는 바꾸지 않는다(가짜 값은 Telemetry에 직접 넣고 틱만 부름).

## 폰 앱 (i30 보조화면)

이미 있던 `am start` 시험 엑스트라(`--ei page`, `--es open settings:N`, `--es sim`, `--es simnav`, `--es simtrack`, `--ez bar_hide` …, 목록은 `MainActivity.onCreate`·`open()` 주석)를 방송으로도 받는다. 방송은 화면이 떠 있을 때만(먼저 `am start`).

```sh
adb shell am start -n com.i30pd.seconddisplay/.MainActivity --es sim normal --es local i30pd_sim   # 시험 빌드(build.py --test): 가짜 차
adb shell am broadcast -p com.i30pd.seconddisplay -a com.i30pd.seconddisplay.TEST --ei page 3
adb shell am broadcast -p com.i30pd.seconddisplay -a com.i30pd.seconddisplay.TEST --es open settings:2
adb shell am broadcast -p com.i30pd.seconddisplay -a com.i30pd.seconddisplay.TEST --es c "'get phone_screen_fx bar_hide'"
adb shell am broadcast -p com.i30pd.seconddisplay -a com.i30pd.seconddisplay.TEST --es c "'set phone_screen_fx true'"
adb shell am broadcast -p com.i30pd.seconddisplay -a com.i30pd.seconddisplay.TEST --es c dump
adb shell am broadcast -p com.i30pd.seconddisplay -a com.i30pd.seconddisplay.TEST --es sim drop   # 연결 끊김(20초마다) · off(차 꺼짐) · normal(다시)
```

`--es c`: `set KEY VALUE` · `get [KEY..]` · `dump`(앱 버전·페이지·방향·설정 열림·연결·주행·`phone_screen_fx`·`bar_hide`·테마)는 폰 설정(`sd`)에. 가짜 차 엑스트라(`sim`·`simnav`·`simtrack`·`simscene`·`feed`·`replay` 등)는 시험 빌드에서만, 실제 차가 움직이면 거절(`TEST refused …`). `settings:N`의 N은 폰 설정 묶음 번호.

## 못 하는 것

- 차 앱: 블루투스·hscan 끊김 흉내는 없다(K88·에뮬레이터엔 원래 없음). 폰은 `--es sim drop|off`로.
- 설정 화면 안 개별 줄 누르기는 없다: 값은 `set`으로 바꾸고 화면은 `settings N`으로 확인.

## 시간 비교 (2026-12-18, K88 · Android 8.1, 차 앱 + 폰 앱)

같은 묶음: 차 화면 10장 캡처 · 화면 전환 효과 끔/켬 확인 · 가짜 정지 출발 숫자 · 폰 설정 2장.

| 방식 | 걸린 시간 | 실패 | 사람이 고칠 일 |
|---|---|---|---|
| 캡처 + 좌표 탭 | 121초 (차 82 + 폰 39), 가짜 출발 불가 | 1 (목록이 열린 채라 첫 탭이 닫음) | 캡처 보고 좌표 찾기 약 10번 |
| 이 명령 | 54초 (스크립트, 출발 18초 포함) | 0 (처음 만들 때 2: 업데이트 내역 창, `-p` 없음) | 없음 |
| Mobile MCP (claude -p) | 250초, 0/4 | 전부 (탭이 안 됨) | — |

- Mobile MCP의 기기 서버(mobilecli.dex)는 Android 9 이상 API(`setHiddenApiExemptions`)를 불러 8.1 K88·7.0 에뮬레이터·4.2 헤드유닛에서 탭·스와이프가 안 된다. 캡처·앱 실행만 됨.
- 요소 목록(`mobile_list_elements_on_screen`)은 두 앱 모두 `FrameLayout` 하나뿐: 직접 그린 화면이라 글자·버튼 좌표가 안 나온다. Android 9+ 폰에서도 좌표는 캡처를 보고 잡아야 한다.
