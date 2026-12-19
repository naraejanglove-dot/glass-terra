# GLASS TERRA

> 퍼즐을 풀어 빛과 생명을 모으고, 나만의 유리 온실을 복원·성장시키는 힐링형 수집 퍼즐 (Android 우선)

이 저장소는 **Phase 0 (규칙 v1 확정 + 순수 Kotlin 코어 엔진 + JUnit + 1,000판 시뮬레이터)**,
**Phase 1 (손맛 확인용 P0 Android 앱 `app/`)**, **Phase 2 (드래그 앤 드롭 배치 · v2.2 유리 그래픽 고도화 · 앰비언트 BGM 2곡 + SFX 19종 · v2.7 특수 타일 3종(프리즘·태양꽃·봉인된 유리) · 햇살 온실 + 식물 3종 4단계 + 도감 · 스테이지 11~15)** 결과물이다.

- 규칙 전문(1~17장 규칙 v1 + 18~22장 Phase 2): [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md)
- 스테이지 1~15 데이터: [`core/src/main/resources/stages.json`](core/src/main/resources/stages.json)
- 앱: [`app/`](app/)
- CI 워크플로 예시(복사용): [`docs/ci-build.yml`](docs/ci-build.yml)

## 저장소 구조

```
build.gradle.kts / settings.gradle.kts     Gradle 8.7 + Kotlin JVM 1.9.24 (JDK 17)
core/                                       순수 Kotlin 모듈 (Android 의존 0)
  src/main/kotlin/com/glassterra/core/
    HexCoord.kt        axial 좌표 (q, r), 육각 6방향, 픽셀 변환
    TileColor.kt       4색 (산호·민트·블루·골드)
    TrayTile.kt        트레이 타일 종류 (BASIC · PRISM)
    Board.kt           30칸 보드 (행별 3/4/5/6/5/4/3), 배치 가능 칸, 초기 타일, 봉인된 유리 내구도
    Tray.kt            3칸 트레이 (기본 타일 · 프리즘)
    BurstResolver.kt   폭발(10 이상, 초과분 보존) + 파문(+1) 연쇄 + 봉인 피해 + 태양꽃 강제 폭발
    GameEngine.kt      상태 기계, 배치·프리즘 색 선택·태양꽃·봉인, 점수·별·보상, MoveResult(events)
    GameEvent.kt       v2.9 이벤트 14종 + 연출 강도(Level 1~4)
    StageConfig.kt     스테이지·목표·초기 타일 모델
    StageCatalog.kt    stages.json 로드·검증
    TileGenerator.kt   4색 셔플백 + 보드 미등장 색 3연속 배제 + 시드
    Rules.kt           규칙 v1 고정 수치
    MiniJson.kt        의존성 없는 최소 JSON 파서
    HeuristicPlayer.kt / Simulator.kt / sim/SimulatorMain.kt   1,000판 자동 플레이 시뮬레이터
  src/main/resources/stages.json
  src/test/kotlin/com/glassterra/core/     JUnit 4 테스트 75개
app/                                        Phase 1 Android 모듈 (Kotlin + Jetpack Compose + Material3)
  src/main/java/com/glassterra/app/
    MainActivity.kt / GlassTerraApp.kt      진입점, 홈 탭(퍼즐·햇살 온실·도감)·플레이 전환, BGM 전환, 토글
    ProgressStore.kt                        별·점수·물방울/씨앗·식물 성장·온실 복원·토글 (SharedPreferences)
    meta/Garden.kt                          식물 3종 정의·성장 비용(10/20/30)·온실 복원 단계(8pt/단계)
    audio/BgmPlayer.kt                      MediaPlayer 무한 루프 BGM 2곡 (온실·퍼즐, ducking, 백그라운드 정지)
    game/Timeline.kt                        MoveResult(events) → 연출 큐(MoveTimeline), v2.9 타이밍 밴드
    game/GameSession.kt                     GameEngine 연결, withFrameNanos 프레임 루프, 입력 처리
    game/Fx.kt                              파편·파문·충격파 링·봉인 균열·태양꽃·프리즘 등 연출 효과 모델
    ui/BoardArt.kt                          육각 기하, 유리 보드 프레임, 보석(베벨·스페큘러·층), 프리즘·봉인·태양꽃 그래픽
    ui/BoardCanvas.kt                       30칸 보드 단일 Canvas (v2.2·v2.6·v2.9 + Phase 2 특수 타일/드래그 호버)
    ui/TrayCanvas.kt                        하단 3슬롯 트레이 Canvas (탭 선택 + 드래그 시작)
    ui/DragState.kt                         트레이→보드 드래그 고스트·호버 상태
    ui/GameScreen.kt / ResultOverlay.kt     HUD·힌트·태양꽃 버튼·프리즘 색 선택·드래그 고스트·클리어/실패 팝업
    ui/StageSelectScreen.kt                 스테이지 1~15 선택 / 이어하기 (2열 스크롤 그리드)
    ui/HomeScreen.kt                        하단 탭(퍼즐·햇살 온실·도감)
    ui/GreenhouseScreen.kt / PlantArt.kt    햇살 온실(배경 이미지 + 식물 3종 4단계 Canvas + 물 주기·해금·복원)
    ui/CodexScreen.kt                       식물 도감 (발견/개화·단계·설명·획득 경로)
    audio/SfxPlayer.kt / Haptics.kt         SoundPool SFX 19종 · Vibrator/VibratorManager 햅틱 3종
  src/main/res/raw/*.ogg                    합성 SFX 19개 + BGM 루프 2곡 (tools/generate_sfx.py · generate_bgm.py)
  src/main/res/drawable-nodpi/greenhouse_bg.webp  햇살 온실 배경 (AI 생성 이미지, tools/art/greenhouse_bg_raw.png)
  src/test/java/.../MoveTimelineTest.kt     연출 타이밍·큐 재생 일치 JUnit 9개
  src/test/java/.../meta/GardenTest.kt      식물 성장 비용·온실 복원 단계 JUnit 5개
  src/main/res/...                          아이콘(적응형 벡터), 테마, 문자열
tools/generate_sfx.py                       numpy 합성 + 스테레오 리버브 + ffmpeg(Vorbis) SFX 생성 스크립트
tools/generate_bgm.py                       tools/bgm_src/*.mp3 → 54초 무한 루프 OGG (eq-power 크로스페이드)
tools/bgm_src/*.mp3 · tools/art/*.png       BGM 원본(60초 인스트루멘탈) · 온실 배경 원본 이미지
docs/glass-terra-rules-v1.md               규칙 v1(1~17장) + Phase 2(18~22장: 특수 타일·스테이지 11~15·시뮬레이션·온실·도감)
docs/ci-build.yml                          `.github/workflows/build.yml` 로 복사해 쓰는 CI 워크플로 예시
```

## 실행

JDK 17과 Android SDK(플랫폼 android-36, build-tools 35.0.0)가 필요하다
(`JAVA_HOME`, `ANDROID_HOME` 또는 루트 `local.properties` 의 `sdk.dir`).

```bash
# 단위 테스트 + 1,000판 시뮬레이션 테스트 (core 75개)
./gradlew :core:test

# 1,000판 시뮬레이션 표만 따로 보기 (스테이지 1~15 × 1,000판 = 15,000판)
./gradlew :core:simulate
./gradlew :core:simulate -Pgames="500 2026 11"

# Phase 2: 코어 테스트 + 앱 타임라인/가든 테스트(14개) + 디버그 APK 빌드
./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk

# 합성 사운드(SFX) · BGM 루프 다시 만들기 (numpy + ffmpeg 필요)
python3 tools/generate_sfx.py
python3 tools/generate_bgm.py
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

## Phase 1.5 + Phase 2 앱

- **드래그 앤 드롭**: 트레이 타일을 끌어 보드에 놓는다(손가락 위로 살짝 띄운 고스트 타일, 유효 칸 하이라이트+미리보기,
  보드 밖에서 놓으면 취소). 탭 선택 → 칸 탭 배치도 그대로 동작.
- **v2.2 그래픽 고도화**: 반투명 유리 보드 판넬·오목한 셀, 4색 보석(내부 그라데이션·베벨·스페큘러·스택 층),
  폭발 충격파 링·빛 번짐·강화 파편, 프리즘 무지갯빛 보석, 태양꽃 빛기둥, 봉인 유리 결정 테두리·균열.
- **사운드**: 스테레오 리버브를 입힌 SFX 19종 + 54초 무한 루프 앰비언트 BGM 2곡(온실·퍼즐). 상단·홈에서 BGM/SFX/햅틱 토글.
- **Phase 2 콘텐츠**: 프리즘 타일(색 선택) · 태양꽃(연쇄 에너지 3칸 → 스택 즉시 폭발) · 봉인된 유리(폭발로 내구도 감소)
  + 스테이지 11~15. 하단 탭 **햇살 온실**(식물 3종 × 씨앗→새싹→봉오리→개화, 물방울로 성장, 씨앗으로 해금, 온실 복원 4단계)
  + **도감**(발견/개화·설명·획득 경로). 미소녀 캐릭터 없음.

`./gradlew :core:test` 는 `SimulatorTest` 에서 스테이지 1~15 각 1,000판(15,000판)을 자동 플레이해
클리어율·평균 이동 수·막힘률·연쇄 발생률·Phase 2 기믹 지표를 표로 출력하고, 목표 커브 안에 들어오는지 검증한다.

| 구간 | 목표 클리어율 | 최종 (기본 시드 2026, 스테이지당 1,000판) |
|---|---|---|
| 스테이지 1~4 | 95% 이상 | 100% |
| 스테이지 5~8 | 80~90% | 83.1% ~ 86.0% |
| 스테이지 9~10 | 65~80% | 74.5% ~ 75.2% |
| 스테이지 11 (프리즘) | 80~92% | 87.3% |
| 스테이지 12 (태양꽃) | 70~92% | 75.0% |
| 스테이지 13~15 (봉인·종합) | 65~85% | 74.9% ~ 84.0% |

자세한 Phase 2 규칙·수치·밸런스 판단(봉인 내구도 1 적용 근거 포함)은 [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md) 18~22장을 본다.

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
