# 데이터 엔진 · 화면 분리 설계안

> **지금 코드 기준 요약 (2026-12-05, `beta`)** — 1~6단계 구현 끝. 아래 본문은 12-03 설계안이고, 구현이 다른 곳은 이 표가 맞다. 지켜야 할 원칙은 [ENGINE_UI_RULES.md](ENGINE_UI_RULES.md).
>
> | 설계안 | 지금 코드 |
> |---|---|
> | `CarEngine.hold(who)` | 수집 hold는 `VehicleDataClient.hold(ctx, who, on)`(DashboardActivity·FloatService). 첫 hold가 `VehicleDash.engine(ctx,true)`로 엔진 틱·GPS를 켬 |
> | 50 ms 타이머 틱 | hscan 덩어리 도착 때 틱(`VehicleDash.hscanArrived` → `CarEngine.Pace`, 최소 간격 30 ms) + 값이 없으면 0.9 s 대체 틱. 12-05 실측 hscan 81 ms 간격 |
> | 별도 `CarState` 파일, `float[] value`·비트마스크 | `CarEngine.CarState`(중첩 클래스): `at, seq, Telemetry.Sample[] samples, profile, cue, downs, shiftTarget, clutchIn`. 화면은 `CarEngine.state`(volatile)를 읽고, 바꿀 땐 배열 복사 |
> | 틱이 판정·기록·소리 모두 | 둘로 나눔: `CarEngine.tick`(car-engine 스레드, 스냅샷·판정만) → `VehicleDash.engineMain`(메인, 상태 하나에 한 번: DriveStats·SpeedCal·소리·차임·택시·에코·정비·출력 학습·플로팅 최대값) |
> | 화면이 `CarState`만 | 엔진 상태가 `STALE_MS`(1 s)보다 오래되면 화면이 직접 읽는 대체 경로(`CarEngine.judge`)가 남아 있음 |
> | 5단계 기록 | `InputLog`(`/sdcard/i30pd_engine_in.bin`, 8 MB 회전, `/sdcard/i30pd_engine_rec` 있을 때만) |
> | 6단계 출구 | `CarOutlet`(로컬 소켓 `localabstract:i30pd_engine`, 10 Hz JSON, `/sdcard/i30pd_engine_out` 있을 때만) |
> | 계기판↔플로팅 소리 | `SoundYield.wanted`: 플로팅 소리가 켜져 있으면 계기판을 떠난 뒤 2 s 유예(12-04 끊김 수정) |

- 기준: 공개 레포 `origin/beta` **6c3f810** (2026-12-03, v1.26.6 병합 직후). 본문 줄 번호는 이 커밋 기준(지금 코드와 다름).
- 범위: 조사와 설계만. 코드 변경·커밋·차 접속 없음.
- 전제(owner 합의): 4.2 헤드유닛, CPU·메모리 약함, 순정 CarPlay가 부팅 때 항상 먼저. **프로세스는 그대로, 같은 앱 안에서 코드로 나누기**가 1차 목표. 단계마다 test 배포·실차 확인.

---

## 0. 요점

**지금 문제 (5줄)**
1. 값 계산·판정·기록·소리가 **그리기 안에서** 돈다. 제로백·구간 기록(`DriveStats`), 택시 요금·에코 누적(`ClusterKit.background`), 변속음·차임 판정이 `PitRenderer.draw`/`VehicleDash.onDraw` 안에 있어서, 계기판이 안 그려지면(플로팅만 떠 있거나 내 차 3D 화면일 때) 멈춘다. 서킷 랩도 같은 버그였고 12-03 `CircuitTrack`으로 고쳤다.
2. 같은 판정이 **두 갈래**로 나뉘어 있다. 계기판이 떠 있으면 `VehicleDash.onDraw`가, 플로팅만 있으면 `VehicleDash.shiftTick/chimeTick/soundTick`(FloatService가 부름)이 같은 일을 한다. 각자 엣지 객체와 설정 사본(`floatBeepSound`, `FLOAT_DOWNS`, `FLOAT_CHIME`…)을 따로 들고 있다. 11-30 "소리가 대시보드를 한 번 켜야 난다"가 이 구조에서 생겼다.
3. `Telemetry.snapshot()`은 부를 때마다 `Sample` 83개를 새로 만든다. 이걸 그리기·플로팅 틱·정비 틱이 **틱마다 따로** 부르고, 엔진 사운드 스레드도 `sample()`을 따로 읽는다. 그래서 짧게 쓰고 버리는 객체가 초당 수천 개 생기고(Dalvik GC 부담), hscan 해석 스레드와 같은 잠금을 두고 다툰다.
4. 수집 시작·중지가 **화면 수명에 묶여 있다**. TBT(`TbtReader`)는 계기판 View가 붙어 있을 때만 돌아서 플로팅에서는 길안내가 없다. GPS·미디어 수신기는 사용처마다 따로 hold한다. `VehicleDataClient`는 Activity와 FloatService가 서로 넘겨준다.
5. 전역 static 상태가 많다. `shared/vehicle`에 바뀔 수 있는 static 필드가 약 156개다(FloatPanel 27, EcoCluster 17, VehicleDash 17, MaintLog 12…). `VehicleDash`(1,340줄) 한 파일이 View·설정·소리·정비·출력 학습·플로팅 연결을 모두 맡고 있다.

**단계 계획 (표)**

| 단계 | 이름 | 옮기는 것 | 크기(대략) | 위험 | 실차에서 볼 것 |
|---|---|---|---|---|---|
| 1 | **엔진 틱 하나** | 새 `CarEngine`(메인 스레드 50 ms 틱): 스냅샷 1회/틱, `DriveStats`·변속/다운시프트/차임 판정·`maintTick`/`powerTick`·`SpeedCal`을 그리기에서 뺌. 플로팅용 따로 길(`shiftTick`·`chimeTick`·`FLOAT_*`)은 지움 | +200 / −220줄, 4파일 + 새 1 | 낮음 (스레드 그대로) | 내 차 3D·플로팅만 켠 상태에서 제로백 → 기록실에 남는지, 플로팅 변속음·차임 |
| 2 | 수집 한 곳 | `CarEngine.hold(who)`가 VehicleDataClient·GPS·TBT·미디어를 켜고 끔. Activity·FloatService는 hold/release만 | +120 / −100, 5파일 | 중 (부팅 순서) | 부팅 로그에서 CarPlay가 먼저인지(BootQuiet), 플로팅 TBT |
| 3 | 누적 계산 빼기 | 택시 요금·에코 트립·FloatPanel 최대값/그래프 누적을 화면 객체에서 엔진 소유 "미터"로. 엔진 설정은 prefs 리스너로 한 번만 읽음 | +300 / −250, 6~8파일 | 중 (화면 여러 개) | 플로팅만으로 택시 미터가 오르는지, 에코 트립 |
| 4 | 불변 `CarState` + 엔진 스레드 | 틱을 `HandlerThread("car-engine")`로 옮김. 틱마다 불변 `CarState`를 volatile 하나로 내놓음. 화면은 `seq`가 바뀌었을 때만 그림 | +350 / −200, 많음(렌더러 시그니처) | 높음 (동시성) | FLOAT fps·draw_ms 로그, 렉 체감, CPU 기록 줄 |
| 5 | 기록·재생 | 엔진 입구(입력)를 bin으로 기록하고, 에뮬레이터·호스트 시험에서 그대로 재생 | +250 (새 파일 위주) | 낮음 | 진단 기록에 bin 붙는지(용량) |
| 6 (선택) | 외부 화면 출구 | `CarEngine.subscribe(sink, hz)` + 같은 프로세스 안 전송(파이·폰 웹) | 필요할 때 | 낮음 | 파이·폰에서 값이 보이는지 |

**1단계 제안**: `CarEngine` 한 파일을 만들어 메인 스레드 Handler로 50 ms마다 돌린다. 계기판이 떠 있든 플로팅만 있든 이 틱 **하나만** 판정·기록·소리를 맡는다. 새 스레드는 만들지 않으니 동시성 위험이 늘지 않는다. 효과는 세 가지다. ① 제로백·구간·기록실이 화면과 상관없이 기록된다. ② 소리 길이 하나로 줄어 "대시보드를 열어야 소리가 남" 같은 종류의 버그가 사라진다. ③ 스냅샷이 틱당 1회로 줄어 할당과 잠금 다툼이 준다.

**프로세스 분리 결론**: **지금은 하지 않는다.** 빈 프로세스 하나도 에뮬레이터에서 PSS 3.1~3.5 MB(RSS 16~19 MB)를 쓰고, 부팅 때 프로세스를 하나 더 띄우는 시간(실차 기준 앱 프로세스 시작 1.2~2.5 s)이 CarPlay와 겹친다. 반면 얻는 것(화면이 죽어도 기록은 산다)은 1~4단계와 FloatService 포그라운드로 대부분 얻는다. 파이·폰 웹도 같은 프로세스 안의 출구 스레드 하나로 충분하다. 다시 볼 조건은 §7에 있다.

---

## 1. 지금 구조

### 1.1 앱 · 프로세스 · 서비스

| 앱(패키지) | 프로세스 | 구성 요소 | 하는 일 |
|---|---|---|---|
| 계기판 `com.veloster.dashboard` | 메인 | `DashboardActivity` → `VehicleDash`(View) | 화면 전부, 설정 UI |
| | 메인 | `FloatService`(포그라운드, 창 떠 있을 때) | 플로팅 창, 계기판이 없을 때 소리·정비 틱 |
| | 메인 | `BootReceiver` | 부팅 때 플로팅 시작(우선순위 없음, CarPlay 다음) |
| | `:navipatch` | `NaviPatchService` | 순정 내비 패치(무거운 부분은 별도 dalvikvm) |
| 내 앱 `com.veloster.carplayhub` | 별도 앱 | HubActivity, QuickEntryService 등 | 차 값은 읽지 않음. 가장자리 버튼·USB 업데이트·배터리 통계 |

계기판 Activity와 FloatService는 **같은 프로세스**라서 static 메모리를 그대로 같이 쓴다(통신 비용 0). 이 구조가 지금 "값 하나를 둘이 같이 본다"가 공짜인 이유이고, 프로세스를 나누면 이걸 잃는다.

### 1.2 값을 받는 곳 (수집)

| 출처 | 클래스 | 스레드 / 주기 | 들어가는 곳 | 시작·중지 주인 |
|---|---|---|---|---|
| hscand fanout 소켓 `hscan_mux` | `HscanDataClient` → `HscanFrameDecoder` | `n-hscan-read`, `n-hscan-decode` 데몬 2개, 차가 40~80 ms마다 보냄 | `VehicleDash.hscanPd` → `Telemetry` | VehicleDataClient (점화) |
| NMode / VehicleInfo / BCM / PGS / VideoSetup (마이컴 서비스 콜백) | `VehicleDataClient` | 바인더 스레드 콜백, 빠진 서비스는 2→30 s 재시도(메인 Handler) | `VehicleDash.rpm/gforce/…` → `Telemetry`, `DayNight.oemDim` static | Activity·FloatService가 `shared()`를 넘겨줌 |
| OBD 능동 폴링 | `ObdLive` + `ObdSchedule` | 스레드 1개, 예산 기반 간격 | `VehicleDash.obd` → `Telemetry` | VehicleDataClient.pollers |
| 블루링크 tm_hscan | `TmHscan` | 스레드 1개, 3 s | `VehicleDash.tm` → `Telemetry` | 〃 |
| GPS | `Gps` | `HandlerThread("gps")`에서 받아 **메인으로 post**, 1 s | `GpsFix` static, `CircuitTrack.NOW` | `Gps.hold(who)` — VehicleDash View, FloatService |
| 순정 내비 TBT | `TbtReader` | 스레드 1개, 1.5 s, cluster 서비스 dump | `Tbt` static | **VehicleDash View attach만** → 플로팅에선 안 돎 |
| 내비 OSD(패치된 내비 방송) | `NaviOsd` | 브로드캐스트 수신 | 자기 View | 계기판 화면에 있을 때만 |
| 미디어 | `MediaReceiver` → `MediaState` | 브로드캐스트 | static `mediaState` | View attach, `floatMusic` |

### 1.3 계산하는 곳

- **`Telemetry`**(937줄): 신호 83개(값·유효·시각·changed·history·peak), 6MT 기어 추정, 부스트 거르기, 차종(연료·변속기) 감지, OBD/tm/hscan 해석. 모든 공개 메서드가 `synchronized`이다. 엔진의 핵심 상태로 이미 잘 분리돼 있다. **이건 그대로 엔진 안에 둔다.**
- 그 밖의 계산은 흩어져 있다(§2).

| 계산 | 지금 위치 | 언제 돎 |
|---|---|---|
| `DriveStats.update`(제로백·구간·기록실·변속 코치·기어비 학습) | `PitRenderer.draw` :212 | 계기판이 그려질 때만 |
| `ShiftGuide.evaluate` / `RevMatch.downs` (변속·다운시프트 신호) | `PitRenderer.draw` :211-213, 또 `VehicleDash.shiftTick` :823 | 둘 중 살아 있는 쪽 |
| 변속음·다운시프트음·과속 차임 엣지 | `VehicleDash.onDraw` :945-950, 또 `shiftTick`/`chimeTick` :815-833 | 〃 (엣지 객체 따로) |
| 택시 요금·에코 트립 누적 | `ClusterRenderer.tick` → `ClusterKit.background` (PitRenderer :207-208) | 계기판이 그려질 때만 |
| `SpeedCal`(GPS 속도 보정 학습) → `Telemetry.speedScale` static | `VehicleDash.onDraw` :917-922 | 계기판이 그려질 때만 |
| 출력·토크 곡선 학습 `PowerCluster.learn` + 저장 | `maintTick` → `powerTick` :994 | onDraw, run(3D일 때), FloatService.run — 호출처 3곳 |
| 정비 주행 누적 `MaintLog.tick` | `maintTick` :1004 | 〃 |
| 플로팅 최대값·그래프 `FloatPanel.track` | `VehicleDash.onDraw` :914, `run` :881 | 계기판 쪽 루프 |
| 서킷 랩 `CircuitTrack` | `Gps.fix` (12-03부터) | GPS 받을 때 — **이미 화면과 분리됨, 따라 할 본보기** |
| 엔진 사운드 합성 | `EngineSound` 자기 스레드가 `DATA.sample()`을 직접 읽음 | 소리 켰을 때 |
| DPF 재생 끝 주행거리 저장 | `VehicleDash.run` :892 | 계기판 루프 |

### 1.4 쓰는 곳 (화면)

- `VehicleDash.run()` (:866): 메인 스레드 루프. 주기가 화면마다 다르다(목록 1 s / 그래프 250 ms / 레이스 50 ms / 탭 100 ms / 미디어 알림 16 ms). `invalidate()` → `onDraw` → `PitRenderer.draw` → 화면별 렌더러 약 30개.
- `FloatService`: Choreographer로 50 ms 틱(글라이드 중엔 30 ms). `FloatPanel.tick`이 바뀐 게 있을 때만 다시 그린다(이미 "바뀌었을 때만 그리기").
- `NaviHud`: 500 ms 폴링으로 `Tbt`를 읽는다. 내 차 3D(`car3d`): GL 스레드.
- 내 앱: 차 값을 읽지 않는다.

### 1.5 스레드·타이머 한눈에

```
메인(UI) ─ VehicleDash.run (16~1000 ms) ─ onDraw: 스냅샷·판정·소리·그리기
        ─ FloatService Choreographer (50 ms): floatSamples·shiftTick·chimeTick·soundTick·maintTick·그리기
        ─ VehicleDataClient 재시도 Handler, Gps.fix(post), NaviHud(500 ms)
n-hscan-read / n-hscan-decode ─ Telemetry.hscanPd (synchronized)
obd ─ ObdLive (예산 간격)      tm ─ TmHscan (3 s)      tbt ─ TbtReader (1.5 s)
gps (HandlerThread) → 메인     engine-sound ─ DATA.sample() 직접    shift-beep/speed-chime/… ─ 소리마다 스레드
바인더 스레드 ─ 마이컴 콜백 → Telemetry
```

---

## 2. 화면과 엉켜 있는 곳

| # | 어디 | 무엇이 엉켰나 | 실제 증상 / 위험 |
|---|---|---|---|
| E1 | `PitRenderer.draw` :212 `stats.update` | 제로백·구간 기록·기록실 저장이 그리기 안에 있음 | 내 차 3D 화면(`behindHidden`이면 onDraw가 일찍 끝남, :913)이나 플로팅만 있을 때 **기록이 안 됨**. 서킷 랩(12-03 고침)과 같은 종류 |
| E2 | `PitRenderer.draw` :207-208 `clusterRenderer.tick`, `eco.background` | 택시 요금·에코 트립 누적이 렌더러 객체 안에 있음 | 계기판을 떠나면 택시 미터가 멈춤. 렌더러를 버리면(trim) 누적도 같이 사라짐 |
| E3 | `VehicleDash.onDraw` :945-950 vs `shiftTick`/`chimeTick` :815-833 | 변속음·다운시프트음·차임 판정이 두 갈래. 엣지 객체(`beepEdge` vs `FLOAT_EDGE`)와 설정 사본(`beepSound` vs `floatBeepSound`)도 따로 | 11-30 "대시보드를 한 번 켜야 소리가 남". 설정을 바꿨을 때 한쪽만 반영될 위험 |
| E4 | `soundTick` :788, `floatEngine` static vs View의 `sound` | 엔진 사운드 주인이 View이거나 static. 둘 중 누가 살아 있느냐에 따라 갈림 | 계기판↔플로팅 전환 때 소리가 끊기거나 겹칠 위험. 설정 dirty 플래그가 따로 |
| E5 | `VehicleDash.onDraw` :917-922 `SpeedCal` | 속도 보정 학습과 `Telemetry.speedScale`(static) 설정이 그리기 안에 있음 | 플로팅만 있을 땐 학습이 안 됨. static이라 시험하기 어려움 |
| E6 | `maintTick` 호출처 3곳 (onDraw :912, run :881, FloatService.run :106) | 250 ms 시간 가드로 겨우 한 번만 돌게 막아 둠 | 새 호출처를 하나 더하면 두 번 셈. 가드를 지우면 바로 버그 |
| E7 | `TbtReader.start`가 `onAttachedToWindow` :863에 있음 | 수집 수명이 View 수명에 묶임 | 플로팅에 길안내를 못 띄움. NaviHud는 따로 500 ms 폴링 |
| E8 | `Telemetry.snapshot` :310 (`Sample` 83개 할당) + `sample()`마다 synchronized | PitRenderer(프레임마다), FloatService `shiftTick`(초당 20회), `maintTick`(초당 4회), GaugeRenderer, EngineSound(스레드) | 플로팅만 있을 때도 `shiftTick` 하나로 초당 약 1,660개를 할당. 계기판까지 켜면 2~3천 개/s → GC_CONCURRENT 멈춤. hscan 해석 스레드와 잠금 다툼 |
| E9 | static 상태 ≈156개 | `FloatPanel`(27), `EcoCluster`(17), `VehicleDash`(17), `MaintLog`(12), `Telemetry.speedScale/torqueUnit`, `GpsFix`, `Tbt`, `DayNight.oemDim` … | 누가 언제 쓰는지 추적하기 어려움. 호스트 시험끼리 상태가 샘. 스레드를 옮기면 경합 |
| E10 | `VehicleDash` 1,340줄 | View·터치·설정 UI·폰트·백업·USB 디버깅·소리·정비·출력 학습·플로팅 연결 | 고칠 때마다 원작 병합 충돌, 리뷰 어려움 |
| E11 | `VehicleDash.run` :892 DPF 재생 거리 저장, :896 진단 로그 | 저장과 진단이 화면 루프에 있음 | 화면이 없으면 저장·로그가 안 남음(진단 기록 빈칸) |
| E12 | `ignition()` :644 → `DATA.clear()` | 점화 상태가 View의 static 진입점을 거침 | 엔진 쪽 누적값(DriveStats 등)을 점화 때 초기화하는 규칙이 없음 |
| (참고) | 설정·목록 중 다시 그리기 | f20cd52에서 목록·설정이 열려 있으면 1 s로 줄임 | 이미 고침. 4단계의 `seq` 비교가 일반 해법 |

같은 값을 여러 곳에서 따로 읽거나 계산하는 곳: `ShiftGuide.evaluate`(2곳), `RevMatch.downs`(2곳), `SpeedChime`(2개), 스냅샷(4곳 + `floatSamples`의 개별 `sample()`), `EngineSound`의 직접 `sample()`, `maintTick`(3곳).

---

## 3. 계기판 ↔ 플로팅 ↔ 내 앱 통신 (지금)

| 경로 | 방식 | 빈도 | 비용 |
|---|---|---|---|
| 계기판 ↔ 플로팅 | 같은 프로세스의 static(`VehicleDash.DATA`, `FloatPanel.*`), `VehicleDataClient.shared` 넘겨주기 | 매 틱 | 사실상 0 (메모리 공유) |
| 설정 | 같은 `SharedPreferences("pit_vehicle_ui")`. 플로팅은 `loadFloat`로 static 사본을 만듦 | 화면 떠날 때·서비스 시작 때 | 작음. 대신 사본이 낡을 위험(E3) |
| 계기판/플로팅 → 내 앱 | `sendBroadcast(QUICK_ENTRY_HIDE).setPackage(hub)` | 20 s(계기판), 30 s(플로팅)마다 | 방송 1건 = system_server AMS를 한 번 거침. 이 빈도면 무시할 만함 |
| 내 앱 → 계기판 | `startActivity` | 사람이 누를 때 | — |
| 패치된 내비 → 계기판 | 브로드캐스트(PNG 바이트 포함) → `NaviOsd` | OSD 뜰 때 | 수십 KB. 가끔이라 괜찮음 |
| `:navipatch` | `MODE_MULTI_PROCESS` prefs + 방송 | 사람이 누를 때 | — |

→ 지금 프로세스 경계를 넘는 건 **드물게 오가는 제어 메시지뿐**이다. 차 값은 경계를 넘지 않는다.

---

## 4. 프로세스 분리 비용

### 4.1 측정 (에뮬레이터 aosp17, Android 4.2.2 ARM, 2026-12-03, 읽기만)

`dumpsys meminfo` (단위 KB, 4.2 열 순서: Pss · SharedDirty · PrivDirty · Heap Size · Alloc · Free)

| 프로세스 | PSS 합계 | Private Dirty | Dalvik 힙 크기 | RSS(ps) |
|---|---|---|---|---|
| `com.android.location.fused` (거의 빈 프로세스) | 3,119 | 1,816 | 2,588 | 16.4 MB |
| `com.veloster.carplayhub` (내 앱, 화면 없음) | 3,450 | 2,084 | 2,780 | 16.4 MB |
| `com.veloster.dashboard` (화면 있음) | 34,570 | 31,312 | 28,112 | 50.6 MB |

- 엔진만 도는 프로세스는 빈 프로세스 3.1~3.5 MB에 Telemetry history(83 신호 × 링 버퍼), PowerCurve, 스레드 5~6개 스택, OBD/hscan 버퍼를 더해 **PSS 6~10 MB로 추정**한다(측정 아님).
- 화면 쪽 메모리(34 MB 대부분 = 비트맵·렌더러)는 프로세스를 나눠도 줄지 않는다. **분리하면 메모리는 순증**이다.
- 바인더 왕복 측정은 시도했으나 실패했다. `app_process`로 dex를 돌렸지만 에뮬레이터가 DexOpt 단계에서 5분 넘게 멈췄다(같은 에뮬레이터를 다른 세션이 쓰고 있었을 수 있음). 그래서 아래는 추정치다.

### 4.2 IPC 비용 추정 (초당 20회, 약 400 B 묶음 기준)

| 방식 | 1건 비용(추정) | 초당 20회 × 구독자 2 | 판단 |
|---|---|---|---|
| 바인더(AIDL 콜백, oneway) | Cortex-A9급에서 왕복 0.1~0.3 ms + Parcel 할당 | CPU 1% 미만 | 쓸 수 있음. 대신 AIDL·죽음 감지(linkToDeath)·재연결 코드가 생김 |
| 브로드캐스트 | system_server AMS를 거쳐 수 ms, Intent 할당이 **system_server 힙에** 남음 | system_server에 초당 40건 | **안 됨**. system_server 힙이 이미 문제다(`system-server-heap-bloat`) |
| 공유 메모리(ashmem `MemoryFile`) + seq 폴링 | 복사 1회, µs 단위 | 거의 0 | 가장 빠름. 하지만 4.2에서 fd를 넘기려면 결국 바인더가 필요하고, 찢긴 읽기를 막는 seqlock을 직접 짜야 함 |
| LocalSocket | 쓰기+읽기 수십 µs | 작음 | 가능. 프레이밍·재연결 코드 필요 |

### 4.3 숫자 말고 드는 비용
- **부팅**: 프로세스 하나가 더 뜬다(실차 앱 프로세스 시작 1.2~2.5 s). BootQuiet로 미뤄도 그 시간 동안 CarPlay·BT와 CPU를 나눠 쓴다.
- **두 번 초기화**: 폰트·언어·차종 감지·설정 읽기를 양쪽에서 다 한다. 설정 공유는 `MODE_MULTI_PROCESS`인데 4.2에서 이 방식은 믿을 만하지 않다.
- **수명이 둘**: LMK가 둘 중 하나만 죽일 수 있다. 재연결·상태 복구 코드가 필요하다.
- **디버깅**: 로그·진단 기록·크래시가 두 곳으로 나뉜다.
- **얻는 것**: 화면이 죽어도 수집·기록은 산다. 하지만 FloatService가 이미 포그라운드라 프로세스는 잘 안 죽고, 지금까지 드러난 문제(E1~E12)는 전부 "같은 프로세스 안에서 그리기에 묶인 것"이다. 프로세스를 나눠야만 고쳐지는 문제는 없다.

→ 결론은 §7에 있다.

---

## 5. 설계

### 5.1 그림

**지금**
```mermaid
flowchart LR
  subgraph SRC[수집]
    H[HscanDataClient<br/>2 threads]
    V[VehicleDataClient<br/>micom callbacks]
    O[ObdLive]
    T[TmHscan]
    G[Gps → main]
    B[TbtReader<br/>View attach만]
  end
  H & V & O & T --> VD[VehicleDash static 진입점]
  VD --> TEL[(Telemetry DATA<br/>synchronized)]
  G --> CT[CircuitTrack ✔ 분리됨]
  B --> TBT[(Tbt static)]
  TEL -->|snapshot 83 alloc| PR[PitRenderer.draw<br/>+ DriveStats·ShiftGuide·택시/에코 누적]
  TEL -->|snapshot| FS[FloatService 틱<br/>+ shiftTick·chimeTick·soundTick·maintTick]
  TEL -->|sample| ES[EngineSound thread]
  VDO[VehicleDash.onDraw<br/>+ SpeedCal·변속음·차임·maintTick] --> PR
  FS --> FP[FloatPanel 그리기]
```

**바꾼 뒤 (4단계 끝)**
```mermaid
flowchart LR
  subgraph APP[같은 프로세스 com.veloster.dashboard]
    subgraph ENG[CarEngine — car-engine 스레드, 50 ms 틱]
      IN[입력: hscan·micom·OBD·tm·GPS·TBT·미디어<br/>hold(who)로 켜고 끔] --> TEL[(Telemetry)]
      TEL --> TICK[틱: 스냅샷 1회 → 판정<br/>DriveStats·ShiftGuide·RevMatch·SpeedCal<br/>CircuitTrack·택시/에코 미터·PowerCurve·MaintLog]
      TICK --> SND[소리 결정 한 곳<br/>변속음·다운시프트·차임·엔진 사운드]
      TICK --> ST[[CarState 불변, seq++<br/>volatile latest]]
      IN -.기록.-> REC[(입력 bin 기록 / 재생)]
    end
    ST --> D[VehicleDash 화면들<br/>보일 때 + seq 바뀔 때만 그림]
    ST --> F[FloatService<br/>같은 규칙]
    ST --> H3[NaviHud · 내 차 3D]
    ST --> X[출구(선택): 파이·폰 웹]
  end
```

### 5.2 "지금 차 상태" 묶음 — `CarState`

불변 객체 하나. 엔진이 틱마다 새로 만들어 `volatile` 참조 하나로 내놓는다. 읽는 쪽은 잠금 없이 `CarEngine.latest()`를 읽는다.

```java
public final class CarState {
    public final long seq, at;            // 틱 번호, elapsedRealtime
    public final boolean ignition, rearCamera;
    public final VehicleProfile profile;
    // 신호 83개: Telemetry 인덱스 그대로(화면 코드를 덜 바꾸려고)
    public final float[] value;           // NaN = 없음
    public final long valid, valid2;      // 비트마스크(83 > 64라 둘)
    public final int[] ageMs;
    // 파생값 (엔진이 계산, 화면은 읽기만)
    public final ShiftGuide.Cue cue; public final int downs; public final boolean clutchIn;
    public final DriveStats.View run;     // 진행 중인 측정·최근 기록(복사본)
    public final Lap lap;                 // 서킷·랩 시계·지난/최고·델타
    public final Meter taxi, eco;         // 누적 미터 값
    public final Tbt.Turn turn;           // 길안내
    public final float speedScale;        // 속도 보정(지금 static을 대체)
    public final int powerCurveVersion;   // 곡선이 바뀌면 화면이 다시 굽기
    public final String maintBanner;
    public Telemetry.Sample sample(int i); // 옮기는 동안 쓰는 어댑터(지연 생성·캐시)
}
```

- **갱신 주기**: 50 ms(초당 20). 차가 40~80 ms마다 보내고 FloatService·레이스 화면이 이미 50 ms라서 여기에 맞춘다. 화면이 더 자주 그릴 때(글라이드·인트로)는 같은 `CarState`를 다시 쓰고 보간은 View가 한다(`Glide`는 View 쪽에 남김).
- **스레드 안전**: 만든 뒤에는 바꾸지 않는다. 배열도 새로 만들어 넘긴다. 엔진 스레드 하나만 쓰고 읽는 쪽은 volatile 읽기 한 번이면 된다. 틱당 할당은 배열 3개 + 파생값 몇 개, 약 2 KB다. 지금은 스냅샷 하나에 `Sample` 객체 83개를 만들고 그걸 여러 번 하니, 할당이 크게 준다.
- **기록·재생**: `CarState`가 아니라 **엔진 입구(입력)**를 기록한다. 판정이 결정적(deterministic)이므로 입력을 재생하면 같은 `CarState`가 다시 나온다. 형식은 HscanDump bin처럼 `[t, kind, len, bytes]`로 한다. 재생은 같은 입구로 넣는다(호스트 시험·에뮬레이터 둘 다). 출력 비교용으로 `CarState`를 CSV로 떨구는 디버그 스위치를 하나 둔다.
- **하지 않는 것**: 신호마다 객체를 만드는 것, 구독자마다 사본을 만드는 것, 직렬화 프레임워크.

### 5.3 데이터 엔진 `CarEngine` — 책임과 경계

**맡는 것**
1. 수집 수명: `hold(who, on)`. 첫 사용자가 오면 켜고 마지막이 가면 끈다(`Gps.hold`와 같은 방식). 점화 변화도 받는다. 부팅 때 언제 hold할지는 지금처럼 FloatService/BootQuiet가 정한다. **엔진이 스스로 일찍 켜지지 않는다.**
2. `Telemetry`(지금 그대로)와 모든 파생 판정·누적: DriveStats, ShiftGuide/RevMatch 엣지, SpeedCal, CircuitTrack, 택시·에코 미터, PowerCurve 학습·저장, MaintLog, DPF 재생 거리, Records 저장.
3. 소리 **결정**: 언제 무엇을 울릴지. 재생 자체는 지금 `ShiftBeep`/`EngineSound` 그대로 쓴다. 엔진 사운드도 엔진이 하나만 소유한다(View의 `sound`·`floatEngine` 두 갈래를 없앰).
4. 자기 설정 읽기: `pit_vehicle_ui` prefs 리스너로 바뀔 때 한 번만 읽는다(static 사본을 없앰).
5. 진단 로그 줄(5 s 요약·1분 전체)과 틱 비용 측정 한 줄.

**맡지 않는 것**: Canvas·View·터치·설정 화면 UI·애니메이션 보간·비트맵·폰트. 이건 전부 화면 쪽이다.

**화면 쪽 인터페이스**: pull 방식 하나면 충분하다.
```java
CarState s=CarEngine.latest();
if(!visible || s.seq==drawnSeq && !animating) return;   // 보일 때 + 바뀌었을 때만
drawnSeq=s.seq; renderer.draw(c, s, now);
```
push 구독(`subscribe(sink,hz)`)은 외부 출구(6단계)가 생길 때 만든다. 지금 화면들은 이미 자기 루프가 있어서 필요 없다.

---

## 6. 단계별 계획

모든 단계에 공통으로 적용한다. 호스트 시험(`tests/`)을 통과해야 하고, `render_audit`·`LayoutAudit` 결과가 변하지 않아야 하며, beta → test 배포 → 실차 확인 → 정식 순서로 간다. 단계 하나가 커밋 묶음 하나이고, 되돌리기 쉬운 크기로 자른다.

### 1단계 — 엔진 틱 하나 (작고 효과 큼)
- **새 파일**: `shared/.../CarEngine.java`. 메인 Looper Handler로 50 ms 틱. `start/stop`은 지금 `VehicleDataClient`를 켜고 끄는 두 곳(Activity onResume/onPause, FloatService settle/onDestroy)에서 부른다.
- **틱이 하는 일**: `DATA.snapshot` 1회 → `ShiftGuide.evaluate`·`RevMatch.downs` → `DriveStats.update` → 변속음·다운시프트음·차임 엣지와 재생 → `SpeedCal.update` → `maintTick/powerTick` → `FloatPanel.track`. 결과(cue·downs·스냅샷·stats)는 엔진 필드로 둔다(불변 `CarState`는 4단계에서).
- **옮기는/지우는 것**
  - `PitRenderer.draw` :206-213: 계산을 지우고 `CarEngine`의 snapshot·cue·downs·stats를 읽음. `PitRenderer.stats`의 주인이 엔진으로 바뀜.
  - `VehicleDash.onDraw` :912-922, :945-950: maintTick·FloatPanel.track·SpeedCal·소리 엣지를 지움.
  - `VehicleDash.run` :881: 내 차 3D일 때 돌던 예외 경로를 지움(엔진이 늘 돎).
  - `VehicleDash.shiftTick`·`chimeTick`과 `FLOAT_EDGE`·`FLOAT_DOWN`·`FLOAT_CHIME`·`floatBeeper` 사본, `FloatService.run` :105-106의 호출을 지움.
- **크기**: 새 파일 약 150줄, 수정 4파일(VehicleDash, PitRenderer, FloatService, DashboardActivity), 순감 20줄 정도.
- **위험**: 낮음. 스레드가 그대로이고(메인), 판정 코드도 그대로이며, 부르는 곳만 한 곳으로 모인다. 주의할 점이 둘 있다. 기존 엣지는 프레임에 맞춰 돌았는데 이제 50 ms 틱에 맞춰 돈다(레이스 화면은 원래 50 ms라 같음). 또 다운시프트음 범위(`downScope`)가 "지금 보이는 화면"을 알아야 하므로, 엔진이 `FloatPanel.screen`이나 View의 screen을 읽는 작은 연결이 남는다.
- **시험**: `DriveStatsTest`·`ShiftGuide` 관련 시험이 그대로 통과해야 한다. 새로 `CarEngineTest`를 하나 둔다(가짜 Telemetry 입력 → 틱 → 제로백 기록이 화면 없이 남는지). 에뮬레이터: 신호 없이 실행해 예외가 없는지.
- **실차에서 볼 것**: ① 내 차 3D 화면을 띄운 채 제로백 → 기록실에 남는지. ② 계기판을 한 번도 열지 않은 부팅에서 플로팅 변속음·차임이 나는지. ③ 계기판 ↔ 플로팅 전환 때 소리가 두 번 나거나 빠지는지. ④ 로그 `ENGINE tick_ms` 평균과 최대.

### 2단계 — 수집 한 곳
- `CarEngine.hold(who,on)`가 `VehicleDataClient`(앱 쪽에 두고 엔진에 "입력 시작기"로 넘김; com.hkmc 스텁 때문)·`Gps`·`TbtReader`·`MediaReceiver`를 켜고 끈다. Activity·FloatService는 hold/release만 부른다. `VehicleDataClient.shared` 넘겨주기와 `client.running()` 분기를 지운다.
- 점화 → `CarEngine.ignition(on)`: Telemetry를 지우는 규칙과, 누적값(DriveStats 진행 중 측정)을 어떻게 할지 한 곳에서 정한다.
- 파일: DashboardActivity, FloatService, VehicleDataClient, VehicleDash(:863-864 attach/detach), Gps, TbtReader. 약 +120/−100줄.
- 위험: 중. 부팅 순서. BootQuiet의 "OBD는 나중에" 규칙을 그대로 지켜야 한다. FloatService만 부팅 때 hold하고, 그 시점은 지금 `settle`과 같게 둔다.
- 시험: `BootOrderTest`, 에뮬레이터 부팅 로그 순서.
- 실차: 부팅 로그에서 CarPlay(Dipo)가 먼저인지, `Float: boot rush, OBD in N s`가 그대로인지. 플로팅에 TBT가 뜨는지(플로팅에 길안내 칸을 붙인다면). 계기판 ↔ 플로팅 전환 때 값이 끊기지 않는지.

### 3단계 — 누적 계산을 화면에서 빼기
- `ClusterKit.background`를 쓰는 화면(택시·에코 등)에서 누적 상태를 "미터" 객체로 떼어 엔진이 소유하게 한다. 화면 객체는 미터를 읽기만 한다. 렌더러를 trim해도 누적이 살아 있다.
- 엔진 설정을 prefs 리스너로 읽는다. `loadFloat`의 static 사본 중 소리·판정 관련(`floatBeepSound`, `FLOAT_DOWNS`, `floatSoundDirty`…)을 지운다. 화면 모양 관련(FloatPanel.shape 등)은 화면 쪽이라 그대로 둔다.
- 파일: TaxiCluster/TaxiFare, EcoCluster, ClusterKit, ClusterRenderer, VehicleDash(loadFloat), FloatPanel 일부. 약 +300/−250줄.
- 위험: 중. 화면마다 누적 방식이 달라 한 화면씩 옮긴다(택시 → 에코 순).
- 실차: 플로팅만 켠 상태로 택시 미터가 오르는지, 계기판으로 돌아왔을 때 이어지는지.

### 4단계 — 불변 `CarState` + 엔진 스레드
- 엔진 틱을 `HandlerThread("car-engine")`(THREAD_PRIORITY_DEFAULT)로 옮긴다. 틱마다 `CarState`를 만들어 내놓는다. `Gps.fix`는 메인이 아니라 엔진 Handler로 post한다(CircuitTrack이 엔진 스레드 전용이 됨).
- 렌더러 시그니처를 `draw(Canvas, CarState, now)`로 바꾼다. 처음엔 `CarState.sample(i)` 어댑터로 렌더러 내부 코드는 거의 안 바꾼다.
- 화면 루프: `seq`가 같고 애니메이션이 없으면 `invalidate()`를 하지 않는다(VehicleDash.run, FloatService는 이미 비슷함).
- static 정리: 엔진 스레드가 쓰는 static(`GpsFix`, `Tbt`, `Telemetry.speedScale`, `DayNight.oem*`, Records)을 CarState 필드나 엔진 필드로 옮긴다. 화면만 쓰는 static은 그대로 둔다.
- 크기: 렌더러 약 30개의 시그니처 변경(기계적) + 엔진 약 200줄.
- 위험: **높음**. 스레드 경계가 생기므로, 화면이 엔진 객체(DriveStats·CircuitTrack 내부)를 직접 만지는 곳을 모두 복사본으로 바꿔야 한다. 1~3단계로 접점을 먼저 줄여 놓는 이유가 이것이다.
- 시험: 호스트 시험에 "엔진 스레드에서 틱, 다른 스레드에서 latest 읽기" 스트레스 시험 하나. `render_audit` 결과가 그대로인지.
- 실차: `FLOAT fps/draw_ms/tick_ms`, `drawStats` 로그, CPU 기록 줄. 렉 체감(사용자). GC 로그(`GC_CONCURRENT` 빈도)를 전후로 비교.

### 5단계 — 기록·재생
- 엔진 입구(입력 메서드들)에 기록기를 하나 둔다. bin 형식이고 크기 상한·회전을 둔다. 진단 기록에 마지막 N분을 붙인다.
- 재생기: 호스트 시험에서 파일 → 엔진 → `CarState` 열을 골든 파일과 비교. 에뮬레이터에서 파일 → 엔진 → 실제 화면.
- 이미 있는 hscan raw/bin 기록(파이 HscanDump)과 형식을 맞추면 오너 기록을 그대로 재생할 수 있다.
- 위험: 낮음(입구에 한 줄씩). 저장 용량과 쓰기 I/O는 기본 꺼짐으로 시작한다.

### 6단계(선택) — 외부 화면 출구
- `CarEngine.subscribe(sink, hz)` 하나를 둔다. 출구 스레드가 `CarState`를 5~10 Hz로 직렬화해 보낸다(파이: USB/adb forward 소켓, 폰 웹: 로컬 HTTP·WebSocket). 같은 프로세스 안에서 한다.
- 실제 외부 화면 계획이 생길 때만 한다(지금 Wi-Fi 칩은 무응답 확정, BT 시리얼은 막힘 — `hu-wifi-esp32-display`).

---

## 7. 하지 않을 것과 이유

| 하지 않을 것 | 이유 |
|---|---|
| 프로세스 분리(엔진 서비스를 `:engine`으로) | 메모리 순증(빈 프로세스만 PSS 3+ MB, 추정 6~10 MB), 부팅 때 CarPlay와 경쟁, 설정 공유가 불안정(MODE_MULTI_PROCESS), 수명이 둘로 나뉨. 지금 드러난 버그는 전부 같은 프로세스 안의 엉킴이다. **다시 볼 조건**: ① 1~4단계 뒤에도 화면 크래시 때문에 기록을 잃는 일이 실제로 측정되거나, ② 화면 메모리 때문에 LMK가 수집까지 죽이는 일이 로그로 확인될 때 |
| 브로드캐스트로 차 값 돌리기 | system_server를 거치고 그 힙에 할당이 남는다. system_server 힙 비대는 이미 겪은 문제다 |
| 통째로 다시 짜기, 렌더러 재작성 | 렌더러 약 30개는 그대로 둔다. 시그니처만 바꾼다. 실차로 검증된 그리기 코드를 다시 짤 이유가 없다 |
| `Telemetry` 쪼개기 | 이미 잠금·해석·history가 한 곳에 잘 모여 있다. 엔진 안에 그대로 둔다 |
| 이벤트 버스·RxJava·DI 같은 틀 | 4.2와 메서드 수, 메모리 비용. 틱 하나와 volatile 하나면 충분하다 |
| 신호별 구독(`subscribe(RPM)`) | 화면은 어차피 여러 신호를 한 프레임에 읽는다. 묶음 하나가 더 단순하고 싸다 |
| 내 앱(hub)에 차 값 보내기 | 지금 필요 없다. 생기면 6단계 출구를 쓴다 |

## 8. 기대 효과

- **버그 종류**: "화면이 안 보이면 계산·기록·소리가 멈춤"(E1·E2·E5·E7·E11)과 "두 갈래 판정이 어긋남"(E3·E4·E6)이 구조적으로 사라진다. 서킷 랩·소리 버그 같은 사례가 다시 나오지 않는다.
- **CPU**: 스냅샷이 프레임·틱마다 여러 번에서 틱당 1회로 준다(1단계). `Sample` 할당이 초당 수천 개에서 4단계 뒤 틱당 배열 몇 개로 준다. 메인 스레드의 판정 일이 엔진 스레드로 가서(4단계) 내비와 나눠 쓰는 UI 스레드가 가벼워진다. 수치는 실차 로그로 전후를 비교한다(지금 추정은 1단계 할당 30~50% 감소).
- **메모리**: 거의 같거나 조금 준다(GC 잔챙이 감소). 프로세스를 안 나누니 늘지 않는다.
- **새 기능 붙이기**: 새 화면은 `CarState`만 읽으면 된다. 새 기록·경고는 엔진 틱에 한 곳만 더하면 된다. 파이·폰 웹은 출구 하나만 붙이면 된다. 재생(5단계)으로 차 없이 화면을 시험할 수 있다.

## 9. 원작(upstream) 이식 영향

- 원작 대비 이미 크게 갈라져 있다. 2be141b 이후 VehicleDash +1,167줄, PitRenderer +1,186줄, Telemetry +682줄이고, 원작 크기는 각각 358 / 482 / 570줄이다. 그래서 원작 변경은 지금도 손으로 옮기고 있다(`upstream-review`).
- **Telemetry 해석부**(원작 변경이 가장 자주 오는 곳)는 그대로 두므로 영향이 없다.
- **렌더러 안 그리기 코드**는 그대로라 이식 난이도가 거의 같다. 4단계의 시그니처 변경(`Telemetry`→`CarState`)은 원작 렌더러를 가져올 때 인자 하나를 바꾸는 기계적 작업이 하나 더 생기는 정도다.
- **VehicleDash/PitRenderer.draw의 계산부**는 원작이 고치면 이제 `CarEngine`으로 옮겨 적어야 한다. 원작 쪽 이 부분은 작아서(원작 VehicleDash 358줄) 부담은 작다.
- 정리: 이식 난이도는 **"조금 늘어남(1~3단계는 거의 없음, 4단계에서 기계적 변경 하나)"**이다.

## 부록 A. 조사 방법
- `git worktree add --detach <scratchpad>/beta origin/beta`에서 읽기만 했다.
- 에뮬레이터 `emulator-5582`(aosp17)에서 `dumpsys meminfo`를 읽었다. 바인더 벤치마크 dex를 `/data/local/tmp`에 올렸다가 DexOpt가 멈춰서 중단했고, 파일은 지웠다. 앱 설치나 설정 변경은 하지 않았다.
