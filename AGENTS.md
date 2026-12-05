# 에이전트 지침

- **코드를 고치기 전에 [`docs/ENGINE_UI_RULES.md`](docs/ENGINE_UI_RULES.md)를 읽고 따른다.** 데이터 흐름(수집 → CarEngine 틱 → 메인 → 화면), 데이터 속도 상한, 그리기 비용 규칙, 순정 우선, 정식/test, 검증, 로그 계약이 들어 있다.
- 원칙을 바꾸려면 owner 승인을 먼저 받고, **문서부터** 고친 뒤 코드를 고친다.
- 설계 상세: [`docs/ARCH_SPLIT.md`](docs/ARCH_SPLIT.md).
- 시험: `python scripts/test.py` 전부 PASS.
