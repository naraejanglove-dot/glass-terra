# GLASS TERRA

> 퍼즐을 풀어 빛과 생명을 모으고, 나만의 유리 온실을 복원·성장시키는 힐링형 수집 퍼즐 (Android 우선)

이 저장소는 **Phase 0 — 규칙 v1 확정 + 순수 Kotlin 코어 엔진 + JUnit 테스트 + 1,000판 시뮬레이터** 결과물이다.

- 규칙 전문: [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md)
- 스테이지 1~10 데이터: [`core/src/main/resources/stages.json`](core/src/main/resources/stages.json)

## 저장소 구조

```
build.gradle.kts / settings.gradle.kts     Gradle 8.7 + Kotlin JVM 1.9.24 (JDK 17)
core/                                       순수 Kotlin 모듈 (Android 의존 0)
  src/main/kotlin/com/glassterra/core/
    HexCoord.kt        axial 좌표 (q, r), 육각 6방향, 픽셀 변환
    TileColor.kt       4색 (산호·민트·블루·골드)
    Board.kt           30칸 보드 (행별 3/4/5/6/5/4/3), 배치 가능 칸, 초기 타일
    Tray.kt            3칸 트레이
    BurstResolver.kt   폭발(10 이상, 초과분 보존) + 파문(+1) 연쇄 처리
    GameEngine.kt      상태 기계, 배치 처리 순서, 점수·별·보상, MoveResult(events)
    GameEvent.kt       v2.9 이벤트 14종 + 연출 강도(Level 1~4)
    StageConfig.kt     스테이지·목표·초기 타일 모델
    StageCatalog.kt    stages.json 로드·검증
    TileGenerator.kt   4색 셔플백 + 보드 미등장 색 3연속 배제 + 시드
    Rules.kt           규칙 v1 고정 수치
    MiniJson.kt        의존성 없는 최소 JSON 파서
    HeuristicPlayer.kt / Simulator.kt / sim/SimulatorMain.kt   1,000판 자동 플레이 시뮬레이터
  src/main/resources/stages.json
  src/test/kotlin/com/glassterra/core/     JUnit 4 테스트 59개
docs/glass-terra-rules-v1.md               규칙 v1 (보드·배치·폭발·연쇄·실패·목표·점수·별·생성기·스테이지·이벤트·시뮬레이션 결과)
```

## 실행

JDK 17이 필요하다(예: `JAVA_HOME=/path/to/jdk-17`).

```bash
# 단위 테스트 + 1,000판 시뮬레이션 테스트 (총 59개, 약 10~20초)
./gradlew :core:test

# 1,000판 시뮬레이션 표만 따로 보기 (스테이지 1~10 × 1,000판 = 10,000판)
./gradlew :core:simulate
./gradlew :core:simulate -Pgames=2000
```

`./gradlew :core:test` 는 `SimulatorTest` 에서 스테이지 1~10 각 1,000판을 자동 플레이해
클리어율·평균 이동 수·막힘률·연쇄 발생률을 표로 출력하고, 목표 커브 안에 들어오는지 검증한다.

| 구간 | 목표 클리어율 | 최종 (기본 시드 2026, 스테이지당 1,000판) |
|---|---|---|
| 스테이지 1~4 | 95% 이상 | 100% |
| 스테이지 5~8 | 80~90% | 83.1% ~ 86.0% |
| 스테이지 9~10 | 65~80% | 74.5% ~ 75.2% |

## 규칙 v1 요약

- **보드**: 30칸 육각형(행별 3/4/5/6/5/4/3), axial 좌표 (q, r), 4색(산호·민트·블루·골드)
- **트레이**: 3칸, 원하는 순서로 선택, 쓴 칸은 즉시 보충
- **배치**: 빈 칸에는 아무 색, 타일이 있는 칸에는 같은 색만, 배치 1회 = 수량 +1
- **폭발**: 10 이상이면 자동 폭발, 10 제거·초과분 보존, 남은 수량이 10 이상이면 한 번 더
- **연쇄(확정)**: 폭발한 칸과 육각 인접(6방향)한 같은 색 스택에 **+1 파문**, 그 결과 10 이상이면 이어서 연쇄 폭발
- **실패(확정)**: ① 보드에 빈 칸이 없고 트레이 3개 모두 배치 불가, 또는 ② 남은 이동 횟수 0인데 목표 미달
- **판정 순서**: 효과 전부 처리 → 클리어 확인 → 실패 확인 → 다음 행동
- **타일 생성**: 4색 셔플백 + 보드 미등장 색 3연속 배제 + 시드 고정
- **점수**: 폭발 n번째 × 100점 + 남은 이동 × 20 + 클리어 보너스 300, 별 1~3 (스테이지별 점수 기준)

자세한 내용과 스테이지 1~10 최종 수치는 [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md) 를 본다.

## 메모

- 이 저장소에는 아직 `app/`(Android) 모듈과 `.github/workflows/` 가 없다. Phase 1(APK 빌드) 에서 추가한다.
- `core` 는 Android 의존성이 전혀 없어 그대로 JVM 테스트·CLI 시뮬레이터·서버 도구에서 돌아간다.
