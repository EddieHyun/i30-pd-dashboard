# 사용자 레이아웃 형식 v1 (커스텀 화면)

차 계기판의 **커스텀 화면**(화면 번호 35)에 그릴 칸 배치 파일. 1단계(2026-12-11): 폰 앱의 칸 배치 페이지를 **[차로 보내기]** 할 때 이 형식으로 바꿔 보낸다. 손으로 써도 된다.

- 읽는 곳: `shared/src/com/veloster/vehicle/CustomLayout.java`(검사·변환), 그리기 `CustomCluster.java`, 시험 `tests/CustomLayoutTest.java`.
- **데이터만**: 식·스크립트·URL·그림·글꼴·#색 없음. 칸 종류·값·색은 아래 이름 목록에서만.

## 예

```json
{"format":"i30pd-layout","v":1,"name":"커스텀 화면","grid":{"cols":12,"rows":6},"tiles":[
 {"kind":"num","sig":"speed","x":0,"y":0,"w":4,"h":2},
 {"kind":"gear","x":4,"y":0,"w":4,"h":4},
 {"kind":"num","sig":"rpm","x":8,"y":0,"w":4,"h":2,"warn":{"hi":6500}},
 {"kind":"bar","sig":"boost","x":8,"y":2,"w":4,"h":2,"range":[-1,2],"label":"부스트"},
 {"kind":"bar","sig":"accel","x":0,"y":4,"w":6,"h":1,"color":"green"}
]}
```

## 필드

| 필드 | 뜻 | 검사 (어기면) |
|---|---|---|
| `format` | `"i30pd-layout"` | 다르면 거절: 레이아웃 파일 아님 |
| `v` | 정수 1 | 숫자 아님 → 거절, 1보다 크면 거절: 앱 업데이트 필요 |
| `name` | 이름 | 제어문자 제거, 24자까지 |
| `grid` | `{"cols":12,"rows":6}` (없어도 됨) | v1 차는 12×6만, 다르면 거절 |
| `tiles` | 칸 목록 | 없음·빈 목록 → 거절, 48개 초과 → 거절 |
| `tiles[].kind` | `num` 숫자 · `bar` 막대 · `gear` 단수 | 모르는 종류(`gauge`, `graph`, `widget` 등) → 빈 칸에 `—` (거절 아님) |
| `tiles[].style` | `bar`의 모양(2단계, 12-11): `ring` 원형 게이지(240°) · `arc` 반원 게이지(180°) · `vbar` 세로 막대. 없으면 가로 막대 | 모르는 모양·`bar` 아닌 칸 → 무시(가로 막대). **옛 앱(test-1211d)은 `style`을 몰라 가로 막대로 그림** |
| `tiles[].sig` | 값 id (아래 표). 폰 v2의 한국어 이름(`"엔진 회전수"`)도 읽음 | 표에 없음 → `—`, 이 차에 없는 값(휘발유의 DPF 등) → `—` |
| `x, y, w, h` | 격자 칸, 정수. 왼쪽 위가 0,0 | 격자 밖 → 안으로 당김, 앞 칸과 겹침 → 그 칸 버림 |
| `label` | 칸 이름 (없으면 값의 영문 이름) | 제어문자 제거, 16자까지 |
| `range` | 막대 눈금 `[min, max]` | min < max, 각 ±100000 안, 아니면 무시(값 기본 눈금) |
| `warn` | `{"hi":n, "lo":n}` hi 이상 빨강(+테두리), lo 이하 주황 | ±100000 밖·숫자 아님 → 무시(값 기본 경고) |
| `color` | 테마 역할: `accent` `text` `muted` `amber` `green` `danger` | 그 밖(#hex 포함) → 종류 기본(숫자 흰색, 막대·단수 강조색) |
| 그 밖의 키 | `$comment`, `id`, `author`, `min_app`, `theme` 등 | 무시(앞 호환) |

전체 한도: **파일 12 KB(UTF-8 바이트)**, 칸 48개, **무게 합 32**(칸은 모두 1, 게이지도: 호 하나 + 숫자로 막대와 같은 호출 수, 32칸 최악이 클래식보다 가볍게, `tests/render/CustomCostTest`), JSON 깊이 64.

## 값 id

**추가만 한다. 이름을 바꾸거나 다른 값에 다시 쓰지 않는다**(`CustomLayoutTest`가 고정 목록과 비교).

| id | 값 | id | 값 | id | 값 |
|---|---|---|---|---|---|
| `rpm` | 엔진 회전수 | `oil` | 유온 | `coolant` | 냉각수 온도 |
| `wheel_fl` `wheel_fr` `wheel_rl` `wheel_rr` | 휠 속도 | `speed` | 차량 속도 | `gear_ems` | EMS 기어 |
| `accel` | 가속 페달 | `brake` | 브레이크 압력 | `lat_g` `lon_g` | 횡·종가속 |
| `steer` | 조향각 | `ambient` | 외기 온도 | `power` `torque` | 출력·토크 (계산) |
| `boost` | 부스트 | `tire_fl` `tire_fr` `tire_rl` `tire_rr` | 공기압 | `tcs` `esc` `abs` | 상태 |
| `soc` | 배터리 SOC | `battery` | 배터리 전압 | `steer_rate` | 조향 속도 |
| `elsd` | e-LSD | `intake` | 흡기 온도 | `selector` | 변속 레버 |
| `odo` | 주행거리 | `load` | 엔진 부하 | `yaw` | 요레이트 |
| `drive_mode` | 주행 모드 | `park_brake` | 주차 브레이크 | `throttle` | 스로틀 개도 |
| `fuel_flow` | 순간 연료소모 | `range` | 주행가능거리 | `avg_fuel` | 평균 연비 |
| `torque_corr` `torque_friction` | 보정·마찰 토크 | `spark` | 점화 시기 | `brake_switch` | 브레이크 스위치 |
| `steer_torque` | 조향 토크 | `door_driver` `door_passenger` `trunk` `hood` | 문 | `wiper` | 와이퍼 |
| `turn_left` `turn_right` | 방향지시등 | `shift_hint` | 변속 권장 | `headlamp` `tail_lamp` `high_beam` | 등 |
| `clutch_pedal` | 클러치 (수동) | `fuel_level` | 연료 잔량 | `cat_temp` | 촉매 온도 |
| `abs_load` | 절대 부하 | `dpf_dp` `dpf_temp` `dpf_regen` `dpf_trigger` `dpf_since_km` `dpf_avg_km` `dpf_soot` | DPF | `egt_cat` | 산화촉매 앞 배기 온도 |
| `clutch_odd` `clutch_even` | DCT 클러치 온도 | `tire_temp_fl` … `tire_temp_rr` | 타이어 온도 | `dct_life_odd` `dct_life_even` `dct_life_low` | DCT 클러치 잔량 |
| `mil` | 엔진 경고등 | `run_time` `idle_time` `drive_time` | 엔진 가동·공회전·주행 시간 | `oil_ecu` | 유온 (ECU 후보) |
| `dct_shaft_odd` `dct_shaft_even` | DCT 축 회전수 | `dct_slip_odd` `dct_slip_even` | DCT 클러치 슬립 | | |

여러 값 묶음: `tpms`(4바퀴 공기압), `clutch_dct`(홀·짝 클러치 온도), `dpf`(포집량·트리거·차압 중 있는 것), `exhaust`(DPF 앞·촉매 앞), 세션 통계 `corner_min_speed`, `corner_max_lat`. 단위(토크 N·m/kgf·m 등)는 앱 설정이 정한다.

## 차에서

- 화면 목록의 **커스텀 화면**(정비·내 차·네온 드라이브·음악과 같은 줄). 폰에서 보내기 전에는 위 예와 비슷한 기본 배치.
- 칸 1개 = 800×428 몸체를 12×6으로 나눈 칸(약 65×70 px). 숫자 크기는 칸 크기에 맞춤.
- 그리기 규칙(`docs/ENGINE_UI_RULES.md`): 파일은 받을 때 한 번 배열로 바꿈(그리기 중 파싱 없음), 판·이름·단위·빈 막대는 정적 층(`PitRenderer` still 4), 숫자는 자리가 바뀔 때만 새 글자·크기. 그리기 호출/프레임: 클래식 89.8, 기본 배치 30.3, 32칸 60.1(`CustomCostTest`).

## 보내는 길

- **폰 → 차 (블루투스)**: 칸 배치 페이지 메뉴 → [차로 보내기]. 가로 배치(12×6)를 이 형식으로 바꿔 설정 `custom_layout`(문자열) 하나로 보낸다. 차의 `RemoteEdits`가 위 검사를 하고 **0 km/h에서 적용**, 늦은 수정 우선. 폰 페이지와 차 화면은 **보낼 때만 복사**(폰에서 고쳐도 차는 그대로).
- **USB 설정 백업**: `custom_layout`은 `pit_vehicle_ui`의 설정이라 `i30pd_settings.json`·내비 저장공간 `settings.txt`·폰의 차 설정 백업에 자동으로 들어간다(묶음 "칸 구성").
- 폰 칸 종류 `graph`(1분 그래프)는 **보낼 때 뺀다**(차에 이력이 없음, 보내기 창에 "그래프 칸 제외 · N"). 폰 화면의 그래프 칸은 그대로.
- **웹 편집기 → QR → 폰**: https://sung9155.github.io/i30-pd-dashboard/layout/ (beta의 `docs/layout/`, 서버·키 없음). 12×6 격자에서 칸을 만들고 테마 색 근사 미리보기, 결과는 QR 코드·파일. QR에는 주소 하나: `…/layout/#d=` + 이 파일을 deflate(raw)해 base64url로 쓴 것(`#` 뒤라 서버로 안 감). 폰 앱 ☷ 사용 화면 → 추가 → **QR로 가져오기**(앱 안 카메라, 인터넷 없음, ZXing 일부) → 새 칸 배치 페이지로 추가(있는 것을 덮지 않음) → [차로 보내기]. 폰 기본 카메라로 찍으면 편집기가 열리고 Android에선 [앱에서 열기](`i30pd://layout?d=…`)로 앱이 받는다. 크기: 보통 10~16칸 QR 버전 14~19, 32칸 다 채움(이름·눈금·경고 모두) 버전 24(`tests/LayoutQrTest`). 버전 25 넘으면 편집기가 "촘촘함" 경고, 40 넘으면 QR 대신 파일 저장 안내.
- 편집기의 값·모양·테마 목록은 앱 코드에서 만든 `docs/layout/tables.js`(`tests/LayoutTablesTest`가 코드와 같은지 검사, 다르면 CI 실패).

## 올리기 (커뮤니티 1단계, 2026-12-11)

- **사용자**: 웹 편집기 [올리기] 또는 폰 칸 배치 메뉴 → [올리기] → 브라우저에 GitHub Discussions 새 글(카테고리 **커스텀 화면 | Custom screens**)이 제목 = 이름, 본문 = `### 설명 | Description`(비워도 됨) · `### 레이아웃 | Layout`(편집기 `#d=` 링크)로 채워져 열린다. GitHub 계정 필요. 손으로 쓴 글도 됨(링크 또는 JSON).
- **검사** (`.github/workflows/layout-share.yml` → `scripts/layout_share.py check` → `tests/render/LayoutSubmit`): 글은 데이터로만 읽음(셸·스크립트에 넣지 않음, 쓰기 권한 없는 단계). 글 64 KB, 레이아웃은 차와 같은 검사(12 KB·48칸·무게 32) + 모르는 값·겹친 칸 거절, 빈 칸은 경고만. 결과 댓글(글을 고치면 다시 검사해 새 댓글) + 미리보기 PNG(브랜치 `layout-previews`). 댓글에 글의 이름은 글자·숫자만.
- **승인**: owner(admin)가 글에 라벨 **갤러리 승인 | Approved** → 워크플로가 admin인지 다시 보고 `docs/layout/gallery/u<글 번호>.json`을 beta에 커밋(차가 읽은 대로 다시 쓴 파일, 작성자 = `@GitHub 아이디`만, 이름 한 언어를 양쪽에) → Pages·CI 실행 → 폰 둘러보기·편집기 템플릿에. 승인 없이는 갤러리에 안 들어감. 승인 뒤 글을 고쳐도 갤러리는 그대로(다시 넣으려면 라벨을 뗐다 다시).
- **손으로**: Actions → Layout share → Run workflow(글 번호, approve). 빼기: 그 `u<번호>.json`을 지우고 `GALLERY_WRITE=1 python scripts/test.py`.
- 한도: 갤러리 목록 256 KB(`Gallery.MAX_INDEX`, 칸 배치 하나 약 2~4 KB → 수십 개). 넘을 때가 오면 목록을 나눔.

## 다음 단계 (하지 않은 것)

3단계 graph·위젯, 4단계 커스텀 화면 여러 개·USB 레이아웃 폴더, 5단계 커뮤니티(1단계 올리기는 위). 새 종류·모양은 같은 `v` 안에서 **키 추가만**(옛 앱은 `—` 또는 가로 막대로 그림), 뜻을 바꿔야 하면 `v`를 올린다.
