# USB 디버깅 A/B 실차 시험

USB 디버깅을 켜는 두 방식 중 어느 쪽이 더 안정적이고 빨리 바뀌는지 실차에서 잽니다. 결과를 보고 owner가 하나를 고릅니다.
지금 앱의 USB 디버깅 버튼은 **A 그대로**입니다. 이 시험 화면은 기본 동작을 바꾸지 않습니다.

| 방식 | 하는 일 | 지금까지 아는 것 |
|---|---|---|
| **A** (지금 포크, `UsbDebugControl`) | `intent.action.FACTORY_TEST` 방송으로 `0A 01` → `65 01`(켜기)·`65 00`(끄기) → `0A 02`, 0.8초 간격 | 11-03 실차에서 켜기·끄기 확인. 지연은 잰 적 없음 |
| **B** (원작 reikop) | `MiscManager.setSystem(5 켜기 / 6 끄기)`만 | 4f943ef2(11-02) 분석: PD(ium 없음)에서는 `persist.sys.dipo.state`만 저장하고 다음 부팅에 rsd가 적용. 그 뒤 부팅마다 CarPlay 꺼짐. 실차에서 잰 적 없음 |

## 시험 화면 (내 앱 1.56)

- 여는 법: 내 앱 → 도구 → **USB 디버깅 / 내 앱 칸 길게 누르기**. 파이에서는 `carpi usbwatch open`(= `am start -n com.veloster.carplayhub/.HubActivity --es page usbab`). 여는 것만으로는 아무것도 안 바뀝니다.
- 버튼: **A 켜기 · A 끄기 · B 켜기 · B 끄기 · 복구 · 자동 왕복 A · 자동 왕복 B · 대기 N초(5/10/20/30) · 상태 다시 읽기 · 기록 저장**
- 누른 뒤 30초 동안 100 ms마다 아래 값을 읽고, 바뀔 때마다 "누른 뒤 몇 ms"로 적습니다.
  - `sys.usb.config`, `sys.usb.state`, `persist.sys.dipo.state`, `persist.sys.usb.config`
  - `/sys/class/android_usb/android0/state`·`functions`·`enable` (없으면 `-`)
  - `dwc` = `/proc/modules`의 `dwc*` 모듈(rsd가 부팅 때 `dwc_usb3`·`dwc3-tcc`를 올림, 없으면 `none`, 못 읽으면 `-`)
- A는 Factory Test 줄을 보낼 때마다 `sent 0A 01` 같은 줄을, B는 `setSystem(5) = true` 줄을 남깁니다.
- 기록: logcat(tag `VNCarPlayHub`, 줄 머리 `USBAB`)과 파일 `/sdcard/i30pd_usbab/usbab-<화면 연 시각>.txt`. 30초 기록이 끝나면 저절로 저장하고, [기록 저장]으로도 저장합니다.
- `persist.sys.dipo.state = debug`이면 상태 글이 빨갛게 바뀌고 "다음 부팅 디버깅 · B 끄기로 복구"가 뜹니다.

## 파이 쪽 (`carpi usbwatch`)

파이는 이 USB 포트로 헤드유닛 adb에 붙어 있습니다. **디버깅을 끄면 파이 adb가 끊깁니다.** PC ↔ 파이는 Wi‑Fi(Tailscale)라 ssh는 남습니다.

| 명령 | 하는 일 |
|---|---|
| `carpi usbwatch start [초]` | 파이에서 100 ms마다 USB 장치(vid:pid)와 `adb get-state`를 보고 바뀔 때만 한 줄 → `car/logs/<날짜>/usbwatch_<시각>.txt` (기본 900초, adb가 끊겨도 계속) |
| `carpi usbwatch show` | 최근 usbwatch 파일 끝 30줄 |
| `carpi usbwatch stop` | 멈춤 |
| `carpi usbwatch open` | 헤드유닛에 시험 화면 띄우기 (정차 중) |
| `carpi usbwatch pull` | 헤드유닛 `/sdcard/i30pd_usbab` → 파이 → PC(`i30pd_port/logs/<날짜>/pi/`) |

파이 시계는 헤드유닛 시각을 따르므로(huclock) 앱 줄의 시각과 파이 줄의 시각을 나란히 놓고 봅니다. 앱의 "누른 시각" → 파이에서 "adb none / 장치 사라짐"까지가 파이에서 본 지연입니다.

## 시험 순서 (시동 켠 상태, 정차, P)

준비: 내 앱 1.56 설치, 파이 연결, USB 디버깅 켜진 상태(파이 adb = device)에서 시작. 무선 카플레이 동글은 빼 둡니다.

| # | 할 일 | 누가 | 볼 것 | 위험 · 되돌리기 |
|---|---|---|---|---|
| 0 | `carpi usbwatch start 1800` · `carpi usbwatch open` | PC | 시험 화면이 뜨고 첫 `USBAB now` 줄 | 없음 |
| 1 | 대기 **10초** 고르고 **자동 왕복 A** | 화면 | 앱: `A off` 뒤 값이 바뀐 ms, `A on` 뒤 다시 켜진 ms. 파이: adb none → device 시각 | 파이 adb가 10초+ 끊김. 안 돌아오면 [A 켜기] 손으로 |
| 2 | 1을 두 번 더 (모두 **3번**) | 화면 | 3번 모두 같은 순서·비슷한 ms인지 | 위와 같음 |
| 3 | **자동 왕복 B** | 화면 | 앱: `setSystem(6)`·`(5)` 뒤 값이 바뀌는지, 몇 ms. 파이: 끊기는지. `persist.sys.dipo.state` 값 | **B 켜기 뒤 persist = debug가 남으면 다음 부팅부터 CarPlay가 꺼짐.** 이번 단계 끝에 [B 끄기 · 복구] |
| 4 | 3을 두 번 더 (모두 **3번**), 매번 끝에 [B 끄기 · 복구] | 화면 | 빨간 경고가 사라졌는지(`persist.sys.dipo.state` ≠ debug) | 위와 같음 |
| 5 | B가 바로 안 바뀌었다면 USB가 꺼진 채일 수 있음 → [A 켜기] | 화면 | 파이 adb = device | 안 돌아오면 시동 껐다 켜기(A는 부팅 뒤 남지 않음) |
| 6 | [기록 저장] · `carpi usbwatch pull` · `carpi usbwatch stop` | 화면·PC | 파일 두 개(`usbab-*.txt`, `usbwatch_*.txt`)가 PC 로그 폴더에 | 없음 |

**B "다음 부팅 적용" 따로 (한 번만, owner가 시동 껐다 켤 때):** [B 켜기] → 빨간 경고 확인 → 시동 끔(3분 넘게 기다려 헤드유닛이 완전히 꺼지게) → 시동 켬 → 파이 adb가 저절로 붙는지·CarPlay가 되는지 확인 → **[B 끄기 · 복구] 누르고 경고가 사라진 것 확인** → 다음 시동에 CarPlay가 돌아오는지 확인.

## 위험한 단계와 되돌리기

- **B 켜기**: `persist.sys.dipo.state = debug`가 저장되면 부팅마다 디버깅으로 켜지고 CarPlay가 안 됩니다. 되돌리기 = [B 끄기 · 복구](setSystem 6) 또는 기존 USB 디버깅 OFF 버튼(persist가 debug면 setSystem 6도 부름), 내 앱 → 바꾼 순정 설정 → USB [되돌리기].
- **A 끄기 / 자동 왕복**: 파이 adb가 끊깁니다. 자동 왕복은 앱이 스스로 다시 켭니다. 안 켜지면 [A 켜기], 그래도 안 되면 시동 껐다 켜기(A는 부팅 뒤 남지 않음 → 일반 USB·CarPlay).
- 계기판의 "시동 때 USB 디버깅 켜기"가 켜져 있으면 다음 시동에 A로 다시 켜집니다(시험 결과와 별개).

## 결과 정리 (시험 뒤 채움)

| 회 | A 끄기 → 값 바뀜 (ms) | A 켜기 → 값 바뀜 (ms) | 파이 끊김 → 다시 붙음 (ms) | B 끄기 → 바뀜 | B 켜기 → 바뀜 | persist 뒤 값 |
|---|---|---|---|---|---|---|
| 1 | | | | | | |
| 2 | | | | | | |
| 3 | | | | | | |
