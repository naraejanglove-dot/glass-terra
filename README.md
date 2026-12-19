# GLASS TERRA

> 퍼즐을 풀어 빛과 생명을 모으고, 나만의 유리 온실을 복원·성장시키는 힐링형 수집 퍼즐 (Android 우선)

이 저장소는 **Phase 0 (규칙 v1 확정 + 순수 Kotlin 코어 엔진 + JUnit 59개 + 1,000판 시뮬레이터)** 과
**Phase 1 (손맛 확인용 P0 Android 앱 `app/`)** 결과물이다.

- 규칙 전문: [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md)
- 스테이지 1~10 데이터: [`core/src/main/resources/stages.json`](core/src/main/resources/stages.json)
- Phase 1 앱: [`app/`](app/)
- CI 워크플로 예시(복사용): [`docs/ci-build.yml`](docs/ci-build.yml)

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
app/                                        Phase 1 Android 모듈 (Kotlin + Jetpack Compose + Material3)
  src/main/java/com/glassterra/app/
    MainActivity.kt / GlassTerraApp.kt      진입점, 화면 전환, 프레임 시계, 사운드·햅틱 토글
    ProgressStore.kt                        별·최고 점수·물방울/씨앗·토글 (SharedPreferences)
    game/Timeline.kt                        MoveResult(events) → 연출 큐(MoveTimeline), v2.9 타이밍 밴드
    game/GameSession.kt                     GameEngine 연결, withFrameNanos 프레임 루프, 입력 처리
    game/Fx.kt                              파편·파문·점수 숫자·배너 등 연출 효과 모델
    ui/BoardArt.kt                          육각 기하, 유리·보석 그라디언트/광택, 문양(원·마름모·물결·별)
    ui/BoardCanvas.kt                       30칸 보드 단일 Canvas (v2.2·v2.6·v2.9)
    ui/TrayCanvas.kt                        하단 3슬롯 트레이 Canvas
    ui/GameScreen.kt / ResultOverlay.kt     HUD·힌트·클리어/실패 팝업
    ui/StageSelectScreen.kt                 스테이지 1~10 선택 / 이어하기
    audio/SfxPlayer.kt / Haptics.kt         SoundPool SFX · Vibrator/VibratorManager 햅틱 3종
  src/main/res/raw/*.ogg                    합성 사운드 12개 (tools/generate_sfx.py 로 생성)
  src/test/java/.../MoveTimelineTest.kt     연출 타이밍·큐 재생 일치 JUnit 5개
  src/main/res/...                          아이콘(적응형 벡터), 테마, 문자열
tools/generate_sfx.py                       numpy 합성 + ffmpeg(Vorbis) SFX 생성 스크립트
docs/glass-terra-rules-v1.md               규칙 v1 (보드·배치·폭발·연쇄·실패·목표·점수·별·생성기·스테이지·이벤트·시뮬레이션 결과)
docs/ci-build.yml                          `.github/workflows/build.yml` 로 복사해 쓰는 CI 워크플로 예시
```

## 실행

JDK 17과 Android SDK(플랫폼 android-36, build-tools 35.0.0)가 필요하다
(`JAVA_HOME`, `ANDROID_HOME` 또는 루트 `local.properties` 의 `sdk.dir`).

```bash
# 단위 테스트 + 1,000판 시뮬레이션 테스트 (총 59개, 약 10~20초)
./gradlew :core:test

# 1,000판 시뮬레이션 표만 따로 보기 (스테이지 1~10 × 1,000판 = 10,000판)
./gradlew :core:simulate
./gradlew :core:simulate -Pgames=2000

# Phase 1: 연출 타임라인 테스트 + 디버그 APK 빌드
./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk

# 합성 사운드(SFX) 다시 만들기 (numpy + ffmpeg 필요)
python3 tools/generate_sfx.py
```

## Phase 1 앱 (손맛 확인용 P0)

- **보드 UI**: 30칸 육각형(3/4/5/6/5/4/3) 단일 `Canvas`. 깊은 청록 유리 온실 배경 위에 4색 반투명 유리·보석 스택
  (그라디언트·테두리 광택·수량만큼 두꺼운 옆면·굵은 숫자 + 색맹 보조 문양·배지).
- **트레이**: 하단 3슬롯, 선택 강조(떠오름·글로우), 배치 가능한 칸 펄스 하이라이트, 불가 칸 터치 시 흔들림(타일 미소모).
- **연출(v2.9)**: `withFrameNanos` 프레임 루프 — 배치 150ms · 폭발 320ms(파편 10개+빛 입자) · 파문 +1 이동 130ms ·
  연쇄 간 130ms · 2연쇄 이상 강조 정지 65ms · 떠오르는 점수 · 연쇄 배너.
- **사운드·햅틱**: SoundPool SFX 12종(선택·배치·파문·폭발·연쇄 상승 차임 1~4단계 펜타토닉·클리어·실패·오류·별),
  Vibrator/VibratorManager 햅틱(배치·폭발·연쇄). 상단에서 SFX/햅틱 음소거 토글.
- **흐름**: 스테이지 1~10 선택/이어하기 → 플레이(스테이지·목표 진행도·남은 이동·점수·재시작·토글) →
  클리어 팝업(별 1~3·점수·보상·다음 스테이지/다시 하기) → 실패 팝업(사유·목표 진행도·즉시 재도전).
  별·최고 점수·물방울/씨앗은 기기에 저장. 스테이지 선택 화면의 "모든 스테이지 열기" 로 잠금을 풀고 바로 확인할 수 있다.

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

- `core` 는 Android 의존성이 전혀 없어 그대로 JVM 테스트·CLI 시뮬레이터·서버 도구·Android 앱(`app`)에서 돌아간다.
- `.github/workflows/` 는 아직 저장소에 없다. CI 에서 APK 를 받으려면 [`docs/ci-build.yml`](docs/ci-build.yml) 내용을
  `.github/workflows/build.yml` 로 추가하면 된다(JDK 17 + Android SDK 내장 러너에서 `:core:test :app:testDebugUnitTest :app:assembleDebug`,
  산출물 `app-debug.apk` 업로드).
- 메모리가 작은 컨테이너에서 `user.home` 이 비어 있으면 debug keystore 경로를 못 찾으니 `./gradlew ... -Duser.home=$HOME` 로 실행한다.
