# 실차 시험 체크리스트

## 2026-12-22 출근 (test-1221u = test-1221-8aab5862, 정식 v1.35.6)

자동: 파이가 켜지면 carwatch가 기록하고, PC 작업 `carpi-verify`(5분마다)가 읽기 확인 → 정차 중이면 최신 test 설치·화면 audit·캡처·되돌림까지 한다. 결과 `i30pd_port/logs/<날짜>/verify_*/index_one_file.html`. APK는 미리 받아 둠(`logs/test_apk/20261221T125013Z`).

- [ ] 0. 출발 전(P): 파이 전원 → `carpi status`로 헤드유닛 adb 확인(무선 카플레이 동글 뺌, USB 디버깅 '내 앱'에서 켬)
- [ ] 1. 엔진음이 켜져 있으면 verify가 화면 묶음을 건너뛴다. 먼저 끄고 지금 값을 적어 둔다: `carpi t 'get engine_sound engine_sound_volume engine_sound_mix engine_sound_engine engine_sound_lead' 'set engine_sound false'`
- [ ] 2. `carpi verify` 한 번(정차): 설치 → `ver` = test-1221-8aab5862, `crash` 0, 조망(0)·파워트레인(36)·부스트(38) audit
- [ ] 3. **DCT 잔량 후보 F**: verify `tcu01a9` 줄. 우리 차 11-12 스캔은 `3624` → 49 / 66. 같으면 저장값 그대로, 다르면 값·주행거리 적기. 조망 캡처의 카드 F 줄 = 상태 줄 값인지
- [ ] 4. 주행 중(읽기만): `carpi autopull 3`, 상단 칩에 '—' 이유 없음, 값 바뀜(`values`)
- [ ] 5. **엔진음 A/B (owner 12-21: 출근길에 함)** — verify가 끝난 뒤, 주행 중 `set`으로(`set`은 주행 중에도 됨, hut.sh는 탭·끊기만 막음). 값을 바꿀 때마다 시각을 owner에게 알리고 반응·끊김을 묻는다. 30초 기록 `Engine sound: … ring late N lead M`은 carwatch logcat에 남는다(`carpi pull`)
  - 5a. BT 음악 켠 채 `carpi t 'set engine_sound_volume 100' 'set engine_sound_mix 100' 'set engine_sound_engine 0' 'set engine_sound_lead 2048' 'set engine_sound true'` (기본 합성 1.6 터보, 186 ms)
  - 5b. 1분 뒤 `carpi t 'set engine_sound_lead 1024'` (93 ms) → 1분 뒤 `'set engine_sound_lead 1536'` (139 ms). 반응이 제일 나은 값을 owner와 고른다
  - 5c. 고른 lead로 `carpi t 'set engine_sound_engine 17'` (4기통 터보 · 물리 모델) 1분 → `'set engine_sound_engine 0'` 1분. 끊김 비교(`ms of CPU per s`·`ring late`·GC paused)
  - 5d. 음악 10초 일시정지 → 다시 재생. `the ring stopped (the output's), waiting` 뒤 바로 이어지는지
  - 5e. 끝: `carpi t 'set engine_sound false' 'set engine_sound_lead 2048'` + 1번에서 적은 volume·mix·engine으로 되돌림
- [ ] 6. 도착(P): `carpi pull` → `carpi off`, 엔진음 쓴 경우 끄고 되돌림

## 플로팅 숫자 크기 (2026-12-22, 실차 확인 남음)

- [ ] owner가 쓰는 플로팅 그대로: 아이들(약 740) → 1000 rpm 넘게 → 아이들. 숫자 크기·단위 자리·왼쪽 시작 줄 그대로(test-1222m부터 안 C). 주행 중 속도 99 → 100 km/h도 같은지.
- [ ] 에코 화면: 같은 구간에서 RPM 숫자 크기 그대로(28).

## 바늘 화면 간격 A/B: 화면 주기에 맞추기 (2026-12-22, 실차 확인 남음)

화면은 60.35 Hz(16.57 ms)인데 33·50·100 ms 타이머는 1~3 ms씩 늦어 가끔 한 주기 더 걸렸다. 새 빌드는 그 vsync에 맞춰 그린다(기본). 데이터·블루투스·소리와는 무관.

1. 시동을 켠 채 정차, 레이스(`screen 5`) → 클래식(`screen 8`) → 신스웨이브(`screen 27`, 가벼운 화면)를 1분씩. 그다음 옛 방식으로 바꿔 같은 순서.
   - 옛 방식: `adb shell touch /sdcard/i30pd_novsync` 뒤 앱 다시 시작. 새 방식: `adb shell rm /sdcard/i30pd_novsync` 뒤 앱 다시 시작 (플래그는 차 데이터가 시작될 때 읽음).
2. 볼 줄: `adb logcat -d -v time -s VehicleDash | grep "draw avg"` 의 `over N frames … steps 1/2/3/4/5/6+`(5초마다).
   - 신스웨이브(page 24, 33 ms): 새 방식은 2번째 숫자(두 주기)에 몰리고 N은 최대 150, 옛 방식은 3번째가 섞이고 좋을 때 146.
   - 레이스(page 2)·클래식(page 5), 50 ms: 새 방식은 3번째에 몰리고 N은 최대 100, 옛 방식은 4번째가 섞이고 기록 중앙 79·85. RPM이 안 변하면 새 값이 없어 프레임을 건너뛰니 같은 조건끼리 본다.
3. 나빠졌는지: `avg`·`max`가 같은지, 끊김이 늘지 않았는지. 눈으로는 정차 공회전에서 바늘이 고르게 움직이는지.

## 엔진음 다음 연결 (test-1222l): '탁'(링 뒤쪽) · '지직'(공회전) · 음악 재개 (2026-12-22 오후, 실차 확인 남음)

12-22 낮 실차(별도 프로세스, 보고서 `D:/Utility/i30-layout-preview/2026-12-22/engine_glitch/index_one_file.html` 맨 위): pcm2p는 내내 RUNNING·trigger_time 그대로(출력 재시작 아님). 늦음 0·리미터 0 %(크기 15)에서도 '탁', 엔진음 끄고 음악만이면 없음. PC 모의: 링이 내는 샘플 = 우리가 쓴 샘플, 반복 지점(22049→0) 튐 없음, 크기 15 %의 이웃 차이 최대 3204 → **'탁'은 링 뒤(믹서·11025→44100 변환·출력) 후보**. 공회전 '지직'은 리미터 출렁임(폭발마다 이득 0.43~0.51 출렁, 1000 rpm 0.23)과 뾰족한 펄스(폭발당 봉우리 3.9개, 1000 rpm 1.3개).

test-1222l 새 숨은 값(기본 = 지금 소리, `carpi t 'set …'`로 바로):
- `engine_sound_ring44` 0/1: 1 = 자동의 링을 44.1 kHz로(우리 쪽 4배 보간 Up4) → 믹서 변환을 안 거침. 바꾸면 페이드 뒤 같은 출력을 그 속도로 다시 연다(로그 `ring 88200 at 44100 Hz`). 에뮬레이터 CPU +10~16 ms/초(코어의 1~1.6 %), 메모리 링 +132 KB(앱 힙)·공유 버퍼 +132 KB
- `engine_sound_smooth` 0/50/100: 1000 rpm 아래만(750 rpm 이하에서 다) 700 Hz 저역 통과 섞기 + 리미터 풀림 최대 5배 느리게. 1000 rpm 이상은 바이트까지 같음. PC: 650 rpm 출렁임 0.43 → 0.30(50) → 0.17(100), 봉우리 3.9 → 1.9개, 크기 −1.8 dB, 저음 그대로
- 튐 기록(늘 켬): 링에 쓰는 샘플에서 이웃 차이가 직전 1초 최대의 1.5배(최소 1000)를 넘으면 `Engine sound: click HH:MM:SS.mmm step N (last 1 s up to M) rpm R limiter gain G % in our sound|seam in|seam out` (다른 스레드가 2초마다). 30초 줄에 `near N min ahead A, steps max S clicks C`(near = 쓸 때 헤드가 한 블록 안에 들어온 횟수)
- 음악 재개 결함 고침(바로 적용): 링이 서 있으면 5초마다 새 트랙(`the ring still stands after N ms, a new track`, 돌아오면 `moves again after N ms (new track k)`)

순서(BT 음악 켠 채, owner가 들을 때만, 정차 중이 편함):
- [ ] 0. test-1222l 설치·`ver` 확인. 지금 값 적기 `carpi t 'get engine_sound engine_sound_volume engine_sound_mix engine_sound_process engine_sound_lead engine_sound_fade engine_sound_hpf engine_sound_smooth engine_sound_ring44'`. `carpi pcmwatch start 1800`
- [ ] 1. **'탁'(링 뒤쪽)**, 지난번 값(process 1·lead 1536)·크기 15 그대로: `set engine_sound_ring44 0` 3분 → `1` 3분 → `0` 3분. owner '탁' 시각을 그때그때 적기(파이 시각)
  - 판단: 그 시각 ±1초에 `click` 줄이 있으면 우리 샘플(종류 보기: in our sound / seam = 늦음 이음새), 없고 `ring late`도 없으면 링 뒤. 44.1k에서만 사라지면 변환이 원인. pcmwatch `trigger`가 바뀌었으면 출력 재시작
  - 경로 0(앞, SPDIF·pcm1p)에서 들은 것은 따로 적는다
- [ ] 2. **'지직'(공회전)**, 정차 공회전·크기 100(지난번 지직 들은 값): `set engine_sound_smooth 0` 1분 → `50` 1분 → `100` 1분, owner가 고른다. 30초 줄 `limiter P %`·`smooth N`. 끝에 가볍게 1500 rpm쯤 올려 '1000 rpm 위는 그대로'인지 한 번
- [ ] 3. **음악 재개**: 음악 일시정지 2분 이상(`the ring stopped` → 5초 뒤 `a new track`) → 다시 재생. 엔진음이 몇 초 안에 오는지, `moves again after N ms (new track k)`
- [ ] 4. 끝: 0번 값으로 되돌림(smooth·ring44는 owner가 고른 값으로 둘지 묻기), `carpi pcmwatch stop`

## 엔진음 '탁' A/B: 별도 프로세스 · 이음새 페이드 · 자동 lead · ves 출력단 (2026-12-22, 실차 확인 남음)

숨은 값 넷(메뉴 없음, `carpi t 'set …'`로 바로 적용, 기본값 = 지금 소리). 근거·PC 모의: `D:/Utility/i30-layout-preview/2026-12-22/engine_glitch/index_one_file.html`.
- `engine_sound_fade` ms(0~40, 기본 0): 링 늦음 때 두 이음새(우리 끝→2초 전 소리, 다시 맞춘 자리)를 그만큼 크로스페이드. PC 모의 5~8 ms에서 이음새 고역 튐 중앙값 8 → 3~5 dB
- `engine_sound_lead_auto` true/false(기본 false): 늦음마다 lead ×1.25(상한 4096 = 372 ms), 10초 늦음 없으면 128씩 고른 lead로. PC 모의(차 늦음 비율 맞춤): 늦음 1/3, 평균 지연 139 → 약 335 ms
- `engine_sound_stage` 0/1(기본 0): 1 = de22ev-ves 출력단(2차 HPF·400~2500 Hz +11 dB·×1.6 소프트 클립·메이크업 100 ms 올림). HPF는 `engine_sound_hpf`(150·120·30·0)
- 로그: 늦을 때 `ring late N fade F lead L [auto]`, 30초 줄 `… lead L [auto], limiter|ves clamp P %`

- `engine_sound_process` 0/1(기본 0): 1 = 엔진음을 별도 프로세스(`com.veloster.dashboard:sound`)에서. 앱은 값 6개·설정만 보내고(소켓, 25 ms), 앱 GC 멈춤이 소리 스레드에 안 닿는다. 앱 값이 10초 안 오면 끔(1초부터 엔진 꺼짐처럼 줄어듦), :sound가 2분에 3번 죽으면 그 실행 동안 예전 방식. 로그 `Engine sound: linked to the :sound process`, `Engine sound (:sound): up, pid N`. 4.2 에뮬레이터(소리 없이): 일부러 GC를 일으켰을 때 링 늦음 예전 분당 25→140회, 별도 프로세스 31→11회(늘지 않음), :sound 메모리 PSS +3.9 MB
- '탁' 시각 맞추기(가설: 이 칩 커널은 출력이 멈출 때 음소거 없이 끊음): 링이 멈추고 다시 돌 때마다 `the ring stopped (the output's), waiting` · `the ring moves again after N ms` 한 줄씩, 트랙을 새로 열면 `Engine sound on:`. owner '탁' 시각과 이 줄 시각을 맞춰 본다

- test-1222i부터 켜고 끌 때: 출력을 새로 열면 무음 200 ms → 0에서 100 ms 페이드 인, 끌 때·소스 바뀔 때·앞 경로 양보 때 80 ms 페이드 아웃 뒤 무음을 다 흘려보내고 멈춤(커널 보고서 1절: 켤 때 20 ms 뒤 음량을 한 번에, 끌 때 음소거 없음). 켜는 소리가 약 0.2초 늦다

순서: 위 절 "엔진음 다음 연결 (test-1222l)"로 옮김. 12-22 낮 실차에서 페이드·자동 lead·출력단 단계는 '탁' 원인에서 빠져 순서에서 뺐다(값은 남음).

## 엔진음 반응 속도 A/B · 물리 모델 끊김 (2026-12-21 밤, test-1221q, 다음 연결 때)

12-21 20:03 test-1221o 실차: owner "볼륨 100, 엔진 100으로 하니 깨지는 소리는 확실히 줄었어. 여전히 반응 속도 및 소리가 마음에 들진 않지만", "물리 소리(4기통 터보 · 물리 모델)는 부담이 많은지 끊김이 좀 있어". 찢어짐은 폰 BT 볼륨이 커서 음악이 크고, 엔진음 게인을 올린 탓(owner). **이번 시험 기준값: 엔진 사운드 볼륨 100 · 엔진 층 100.** 20:07에 파이가 끊겨 엔진음을 끄지 못했다(owner가 끔).

test-1221q: 숨은 값 `engine_sound_lead`(메뉴 없음, 재설치 없이 바로 적용, 256~11025, 기본 2048 = 186 ms), 물리 모델 팩을 프로세스에서 한 번만 읽음(다시 켤 때마다 0.3~0.8초 무음이던 것), 30초 기록에 `synth|loops|recording`과 `lead N`.

순서(파이 연결되면 APK를 파이로 바로: `scp dashboard-i30pd-platform.apk carpi:/tmp/x.apk && ssh carpi 'bash ~/car/instx.sh /tmp/x.apk com.veloster.dashboard'`, 설치 뒤 `carpi t 'screen 8'`로 계기판을 한 번 띄워야 엔진음이 돈다):
- [ ] 0. 엔진음 끄기·되돌리기(아래 0번과 같음)
- [ ] 1. test-1221q 설치, `carpi t dump` 버전 확인
- [ ] 2. owner 허락 뒤 BT 음악 켠 채 `carpi t 'set engine_sound_volume 100' 'set engine_sound_mix 100' 'set engine_sound true'`, 켠 시각 알림
- [ ] 3. lead A/B: `set engine_sound_lead 2048` → 1분 → `1024`(93 ms) → 1분 → `1536`. 바꿀 때마다 시각을 owner에게 알리고 반응·끊김을 묻는다. 30초 기록 `ring late N lead M`의 N 증가를 값마다 적는다
- [ ] 4. 엔진 종류 비교: 기본 합성(1.6 터보 4기통)과 4기통 터보 · 물리 모델을 1분씩. 30초 기록의 `ms of CPU per s`·`ring late`·앱 GC(`dalvikvm( <pid>)` paused)를 비교
- [ ] 5. 음악 10초 일시정지 → 다시 재생. `the ring stopped (the output's), waiting` 뒤 바로 이어지는지
- [ ] 6. 끝: `set engine_sound false`, `set engine_sound_lead 2048`, 볼륨·mix 되돌림, 플로팅 켠 순정 내비

## 엔진음 자동(BT 세션 13) 음악 끊김·크기 (2026-12-21 밤, test-1221o, 실차 확인 남음)

12-21 저녁 owner: "소리는 들리는데 음악이 엄청 끊기고 아직 작아". 원인과 고친 것:
- **끊김**: 4.2 믹서는 스트림 트랙 하나가 모자라면 그 출력을 한 차례씩 건너뛴다. 그래서 같은 출력의 BT 음악도 같이 끊겼다. 언더런은 모노 첫 12초 43회, 스테레오 87초 181회였고, 앱 GC 멈춤은 최대 549 ms였다.
  → 자동(소스 세션)만 2초 정적 루프 트랙(링)으로 바꿨다(test-1221n). 이 트랙은 믹서를 기다리게 하지 않는다. 4.2 에뮬레이터에서 600 ms 멈춤을 넣었을 때 스트림은 언더런 37회, 링은 0회였다.
- **크기**: 엔진 5·200 %는 이미 꽉 차 있었다(2000 rpm RMS −3.4 dBFS, 피크 0). 다만 99 %가 300 Hz 아래였다.
  → 이 경로만 SourceTone(구동 x6 → 150 Hz 아래 컷 → x4 → 리미터 0.9)을 거친다. 300 Hz~3 kHz는 공회전 +13 dB, 2000 rpm +10, 3500 +0.5, 5500 −5.5 dB이고, 전체 에너지는 1~9 dB 줄었다(음악과 더해 넘치는 것도 줄어듦).
- **12-21 19:36~19:43 실차(test-1221n)**: 링으로 켜졌다(우리 트랙 상태 A·0 dB·언더런 0, BT 트랙과 같은 출력). 19:39:41 음악 일시정지 때 링 위치가 1.5초 멈추자 "does not move"로 예전 스트림 트랙에 넘어갔다. 그 뒤 우리 언더런 250→299, BT 중계 트랙(pid 166) 언더런 80→118, BT 스택 `UIPC_SendBuf poll write timeout` · `CRITICAL BUFFER LEVEL DETECTED, RESETTING`. owner: "둘 다 끊기다가 음악이 아예 안 들리고 엔진음만". 엔진음을 끄자 음악이 돌아왔다(19:43:35). 링 쪽은 `ring late` 48→82(2271 rpm에서 1분 17회), 앱 GC 한 번 492 ms.
  → test-1221o: 세션 경로에서는 스트림을 절대 쓰지 않는다. 링이 한 번도 안 움직이거나 쓰기가 거부되면 앞(0x41)으로 간다. 움직이던 링이 멈추면(음악 일시정지 등 출력 쪽) 그대로 기다리고, 다시 움직이면 이어서 쓴다. 늦게 써도 무음 구멍 대신 2초 전 소리가 나온다(링을 지우지 않음). 앞서 쓰기는 186 ms 그대로다. 줄이면 GC 멈춤에 더 자주 늦는다.

순서:
- [ ] 0. 연결되면 소리부터 끈다. `carpi t 'set engine_sound false' 'set engine_sound_mix 0' 'set engine_sound_volume 170' 'get engine_sound engine_sound_mix engine_sound_volume engine_sound_place engine_sound_route'` → false·0·170·위치 3·경로 0 (`tap`은 설정 화면이 열려 있어야 해서 `set`을 쓴다)
- [ ] 1. test-1221o 이상 설치(`~/car/instx.sh`), `carpi t dump`로 버전 확인
- [ ] 2. (owner 허락 뒤, 주행 중 가능) BT 음악 재생 → `carpi t 'set engine_sound_mix 100' 'set engine_sound_volume 200' 'set engine_sound true'`. 켠 시각을 owner에게 알린다. 로그 `Engine sound on: route 5 … session 13 (source's) ring 22050 lead 2048 tone`
- [ ] 3. 1분 뒤 `dumpsys media.audio_flinger`(작음, 4 KB). 우리 트랙 `fCount 22050`·Underruns 0, BT 트랙(pid 166) Underruns가 늘지 않는지. `logcat -d | grep -c 'poll write timeout'`
- [ ] 4. owner: RPM 올릴 때 음악·엔진음이 끊기는지(어느 쪽인지), 엔진음 크기(공회전·2000·3500 rpm)
- [ ] 5. 음악 10초 일시정지 → 그동안 엔진음이 들리는지, 다시 재생하면 음악·엔진음이 바로 같이 나오는지. 로그 `the ring stopped (the output's), waiting`이 나와도 정상(스트림으로 안 넘어감)
- [ ] 6. 30초마다 `Engine sound: … ring late N`. N이 늘어도 이제 무음이 아니라 잠깐 이전 소리다. owner가 "뚝뚝"을 다시 말하면 그 시각과 N을 같이 적는다
- [ ] 7. `ring never moved, route 0 instead` · `ring refused, route 0 instead` · `ring write … route 0 instead`가 보이면 앞(0x41, 음악 줄어듦)으로 간 것이다. 이때도 음악이 사라지면 안 된다
- [ ] 8. 끝: 0번과 같이 끄고 되돌린 뒤 플로팅 켠 순정 내비로

## 엔진 사운드 소리 위치 (2026-12-20, test-1220g, 실차 확인 남음)

설정 → 엔진 사운드 → **소리 위치** `앞 · 전체 · 뒤`(기본 전체). 앞 = 예전 알림 채널(0x41, 펌웨어가 앞으로 정함). 전체·뒤 = 앱 전용
채널(createStreamType)에 `setSoundPosition` 6·4를 넣어 연다. 펌웨어(V141 `startAudioImplTTS`)가 마이컴 `0x207`에 모드 5(KAKAO_TTS_ALL)·4(REAR_TTS)를
보낸다. 근거·후보 비교: `D:/Utility/i30-layout-preview/2026-12-20/sound_route/index_one_file.html`.

정차 P, owner가 직접 듣기. 로그: `carpi logcat 'MicomAudioService|VehicleDash'`.

- [ ] 1. 기준: 소리 위치 **앞** → 앞에서만 들림. 로그 `Engine sound on: … position 3 (firmware) 0x207 mode 3`, 순정 `data = 0x03 0x03 0x02`
- [ ] 2. **전체** → 로그 `Engine sound: mix 0x44 position 6 0x207 mode 5`, 순정 `data = 0x05 0x03 0x02`. 운전석에서 듣고, 뒷좌석에 앉아(또는 뒷문 열고) 뒤 스피커 확인
- [ ] 3. 블루투스 음악을 틀고 2번 반복 → 음악이 끊기거나 작아지지 않는지
- [ ] 4. 엔진음 중 음량 노브 → 어떤 음량 표시가 뜨는지(내비 안내 음량이면 정상), 엔진음 크기가 같이 바뀌는지
- [ ] 5. 공회전·3000 rpm에서 앞과 전체 비교 → 저음이 늘었는지
- [ ] 6. **뒤** → 로그 `position 4 0x207 mode 4`, 순정 `data = 0x04 0x03 0x02`, 뒤에서만 들리는지
- [ ] 7. 양보 켜고 내비 안내·전화 한 번씩 → 엔진음이 줄거나 멈추고 끝나면 다시 나는지
- [ ] 8. 엔진음 끔 → 순정 `data = 0x05 0x03 0x01`(끔). 그 뒤 순정 내비 안내가 원래 자리(앞)에서 나는지
- 실패 판정: 2번이 무음이거나 앞뿐이면 우리 마이컴이 모드 5를 안 따름 → 소리 위치 앞으로 두고 6번(뒤)만 한 번 더. `Engine sound: private mix unavailable` · `route 0 instead`가 보이면 앱이 이미 앞(알림 채널)으로 돌아간 것

## 2026-11-04 점심 (우리 차, 7DCT)

시험 빌드: 테스트 릴리스(`test` 태그 = beta a9b634c, v1.8.0 + 진단 요청 시험). 폰 설치 앱은 v1.8.0(versionCode 5).

### 미리 (점심 전)
- [ ] 설치기에서 `2) 테스트`로 대시보드 설치
- [ ] 폰 설치 앱이 v1.8.0(versionCode 5)인지 확인

### 출발 전, 정차 중 (5분)
1. [ ] 폰 설치 앱 **[주행 기록]** 시작
2. [ ] 설정 → RPM → **변속 목표**를 3000 rpm으로 낮춤 (공도에서 6000까지 안 돌리려고)
3. [ ] 같은 화면 **변속 알림음** 켜기 → **알림음 종류**를 다섯 번 눌러 샘플 듣기
   - 소리가 나는지 / 첫 "삐"가 잘리는지 / 음량
   - 마음에 드는 소리로 두기
4. [ ] v1.8.0 화면 조작 (차에서 처음)
   - 플로팅 버튼 아이콘이 잘 보이는지
   - 택시 **운행 시작 → 운행 종료**
   - 제로백 **측정 준비 → 취소**
   - 랩 타이머 탭 → 길게 → 길게

### 주행 1: 알림음만 (10분 이상)
- [ ] 3000 rpm을 넘길 때마다 **한 번씩** 울리는지
- [ ] 연달아 울리지 않는지
- [ ] 라디오·내비 위에서 들리는지

### 정차: 엔진 사운드 켜기 + 기울기 미션
- [ ] 설정 → 사운드 → **엔진 사운드** 켜기 (출력 경로 `알림 채널 · 앞 스피커`)
- [ ] 오토홀드 끄기·켜기 3번
- [ ] 오토홀드 켜고 평지 5초 정차
- [ ] 오토홀드 끄고 오르막 정차 후 출발
- [ ] 주차하며 후진

### 주행 2: 엔진음 + 알림음 (10분 이상)
- [ ] 알림음이 엔진음 위에 섞여 들리는지
- [ ] **알림음이 끝난 뒤에도 엔진음이 계속 나는지** ← 가장 중요
- [ ] (선택, 동승자) 엔진 사운드 끄고 8비트·아케이드에서 2500 rpm 넘게 밟다 뗄 때 불꽃

### 끝, 시동 끄기 전
- [ ] 변속 목표 기본값으로 되돌리기 (이름 쪽을 누름)
- [ ] [주행 기록] → **[기록 끝]** → zip 공유
- [ ] 설치기 **[진단 기록]** 공유 (`OBD probe` 줄 = 진단 요청 시험 응답, 소리 로그도 여기)
- 전체 30분 이상 주행해야 오일 온도 값을 볼 수 있음

### 결과로 남길 것
- 첫 "삐" 잘림 여부, 한 번씩만 울리는지, 알림음 뒤 엔진음 계속 나는지
- 고른 알림음 종류
- [주행 기록] zip, [진단 기록] 파일

결과를 보고 수동차(N Line 6MT) 오너 요청을 보낸다.

## 실차 결과 (2026-11-04, 7DCT)

- **변속 알림음 ↔ 엔진사운드**: 엔진음 ON일 때 비프가 엔진음으로 나오던 문제 수정(`809d543`). 이제 비프가 엔진음 **위에 섞여** 들리고, 비프 뒤에도 엔진음이 끊기지 않음(체크리스트 "가장 중요" 항목 해결). 단일 알림 경로가 트랙 하나만 통과 → 엔진음 route 0일 때 비프를 엔진 스트림에 믹스.
- **알림음 음량**: 조절 기능 없던 것 추가(`809d543`, 설정→RPM→알림음 음량, −/+ 10%). 실차에서 음량 변경 정상.
- **엔진사운드 경로**: 알림 채널만 가청(전면·베이스 없음) — 전대역 경로는 미결(OBD와 별개, NEXT.md 7).
- **OBD mode 22 프로브**: round 1~3(냉간/5분/11분) 수집. TCU 01A4 바이트 [33]/[35] = DCT 클러치온도(raw °C) 확정. 오일온도·부스트·노크는 난기 30분+ WOT 라운드 필요. → `OBD_PROBE.md`.
- **허브 플로팅 버튼**: 속도계 face(`e1abfa4`) 설치 반영(myapps 56278 B, v10).
- 미수행(이번 주행): 알림음 5종 첫 "삐" 잘림 점검, [주행 기록] zip, 설치기 [진단 기록] 공유 — 다음 주행 때.

## 실차 결과 (2026-11-04 저녁, 7DCT, 빌드 2c8cf77)

- **변속 목표 3000 + 알림음 종류 5종 샘플**: 정상(3·4 OK).
- **엔진 사운드 켜기**: 정상.
- **택시**: 트랙 비트맵 스탬프(`2c8cf77`) 정상, 렉 없음.
- **플로팅 버튼**: 0.06 + 저대비 idle(`e5fe1bb`) — 쉴 때 거의 안 보이고 터치 시 색 복귀, OK.
- **주행 중 알림음**: 3000 넘을 때 정상 작동.
- **OBD 프로브**: 냉간→난기 4라운드(18:20→18:35) 수집. 클러치온도 ×2−40 스케일 재확인 + 냉간~난기 범위(8/10 → 68/62°C) 확보. 엔진온도(E001 [11..12] u16 ÷100°C ≈ 28.9→70.1) 후보 발견. 부스트는 WOT 미발생으로 미포착. → `OBD_PROBE.md` "Evening run".
- 서킷 화면 육안 확인은 미완(주행 전환).
