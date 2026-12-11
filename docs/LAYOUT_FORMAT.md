# 사용자 레이아웃 형식 v1 (내 화면)

차 계기판의 **내 화면**(화면 번호 35)에 그릴 칸 배치 파일. 1단계(2026-12-11): 폰 앱의 칸 배치 페이지를 **[차로 보내기]** 할 때 이 형식으로 바꿔 보낸다. 손으로 써도 된다.

- 읽는 곳: `shared/src/com/veloster/vehicle/CustomLayout.java`(검사·변환), 그리기 `CustomCluster.java`, 시험 `tests/CustomLayoutTest.java`.
- **데이터만**: 식·스크립트·URL·그림·글꼴·#색 없음. 칸 종류·값·색은 아래 이름 목록에서만.

## 예

```json
{"format":"i30pd-layout","v":1,"name":"내 화면","grid":{"cols":12,"rows":6},"tiles":[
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
| `tiles[].sig` | 값 id (아래 표). 폰 v2의 한국어 이름(`"엔진 회전수"`)도 읽음 | 표에 없음 → `—`, 이 차에 없는 값(휘발유의 DPF 등) → `—` |
| `x, y, w, h` | 격자 칸, 정수. 왼쪽 위가 0,0 | 격자 밖 → 안으로 당김, 앞 칸과 겹침 → 그 칸 버림 |
| `label` | 칸 이름 (없으면 값의 영문 이름) | 제어문자 제거, 16자까지 |
| `range` | 막대 눈금 `[min, max]` | min < max, 각 ±100000 안, 아니면 무시(값 기본 눈금) |
| `warn` | `{"hi":n, "lo":n}` hi 이상 빨강(+테두리), lo 이하 주황 | ±100000 밖·숫자 아님 → 무시(값 기본 경고) |
| `color` | 테마 역할: `accent` `text` `muted` `amber` `green` `danger` | 그 밖(#hex 포함) → 종류 기본(숫자 흰색, 막대·단수 강조색) |
| 그 밖의 키 | `$comment`, `id`, `author`, `min_app`, `theme` 등 | 무시(앞 호환) |

전체 한도: **파일 12 KB(UTF-8 바이트)**, 칸 48개, **무게 합 32**(v1의 칸은 모두 1: 클래식보다 무겁지 않게, `tests/render/CustomCostTest`), JSON 깊이 64.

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

여러 값 묶음: `tpms`(4바퀴 공기압), `clutch_dct`(홀·짝 클러치 온도), `dpf`(포집량·트리거·차압 중 있는 것), `exhaust`(DPF 앞·촉매 앞), 세션 통계 `corner_min_speed`, `corner_max_lat`. 단위(토크 N·m/kgf·m 등)는 앱 설정이 정한다.

## 차에서

- 화면 목록의 **내 화면**(정비·내 차·네온 드라이브·음악과 같은 줄). 폰에서 보내기 전에는 위 예와 비슷한 기본 배치.
- 칸 1개 = 800×428 몸체를 12×6으로 나눈 칸(약 65×70 px). 숫자 크기는 칸 크기에 맞춤.
- 그리기 규칙(`docs/ENGINE_UI_RULES.md`): 파일은 받을 때 한 번 배열로 바꿈(그리기 중 파싱 없음), 판·이름·단위·빈 막대는 정적 층(`PitRenderer` still 4), 숫자는 자리가 바뀔 때만 새 글자·크기. 그리기 호출/프레임: 클래식 89.8, 기본 배치 30.3, 32칸 60.1(`CustomCostTest`).

## 보내는 길

- **폰 → 차 (블루투스)**: 칸 배치 페이지 메뉴 → [차로 보내기]. 가로 배치(12×6)를 이 형식으로 바꿔 설정 `custom_layout`(문자열) 하나로 보낸다. 차의 `RemoteEdits`가 위 검사를 하고 **0 km/h에서 적용**, 늦은 수정 우선. 폰 페이지와 차 화면은 **보낼 때만 복사**(폰에서 고쳐도 차는 그대로).
- **USB 설정 백업**: `custom_layout`은 `pit_vehicle_ui`의 설정이라 `i30pd_settings.json`·내비 저장공간 `settings.txt`·폰의 차 설정 백업에 자동으로 들어간다(묶음 "칸 구성").
- 폰 칸 종류 `graph`(1분 그래프)는 v1 차에서 `—`.

## 다음 단계 (하지 않은 것)

2단계 gauge·graph·위젯, 3단계 웹 편집기, 4단계 내 화면 여러 개·USB 레이아웃 폴더, 5단계 커뮤니티. 새 종류는 같은 `v` 안에서 **키 추가만**(옛 앱은 `—`로 그림), 뜻을 바꿔야 하면 `v`를 올린다.
