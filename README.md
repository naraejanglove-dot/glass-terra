# GLASS TERRA

> 퍼즐을 풀어 빛과 생명을 모으고, 나만의 유리 온실을 복원·성장시키는 힐링형 수집 퍼즐 (Android 우선)

이 저장소는 **Phase 0 (규칙 v1 확정 + 순수 Kotlin 코어 엔진 + JUnit + 1,000판 시뮬레이터)**,
**Phase 1 (손맛 확인용 P0 Android 앱 `app/`)**, **Phase 2 (드래그 앤 드롭 배치 · v2.2 유리 그래픽 고도화 · 앰비언트 BGM 2곡 + SFX 19종 · v2.7 특수 타일 3종(프리즘·태양꽃·봉인된 유리) · 햇살 온실 + 식물 3종 4단계 + 도감 · 스테이지 11~15)**,
**Phase 3 (v2.7 부스터 2종(가지치기 가위·트레이 새로고침) + 전용 SFX 2종 · 날짜 시드 일일 도전 + 연속 클리어 보상 · 달빛 온실 + 식물 3종 추가(총 6종) + 도감 확장 · 스테이지 16~20)** 결과물이다.

- 규칙 전문(1~17장 규칙 v1 + 18~22장 Phase 2 + 23~27장 Phase 3): [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md)
- 스테이지 1~20 데이터: [`core/src/main/resources/stages.json`](core/src/main/resources/stages.json)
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
    Tray.kt            3칸 트레이 (기본 타일 · 프리즘 · replaceAll 새로고침)
    BurstResolver.kt   폭발(10 이상, 초과분 보존) + 파문(+1) 연쇄 + 봉인 피해 + 태양꽃 강제 폭발
    GameEngine.kt      상태 기계, 배치·프리즘 색 선택·태양꽃·봉인·가위·새로고침, 점수·별·보상, MoveResult(events)
    Booster.kt         Phase 3 부스터 종류 (SCISSORS · REFRESH)
    GameEvent.kt       v2.9 이벤트 14종 + Phase 3 BOOSTER_USED + 연출 강도(Level 1~4)
    StageConfig.kt     스테이지·목표·초기 타일·부스터/일일 필드 모델
    StageCatalog.kt    stages.json 로드·검증 (스테이지 1~20)
    DailyChallenge.kt  Phase 3 일일 도전 — 날짜(YYYY-MM-DD) 고정 시드 + 템플릿 4종 + 대칭/색 변형
    TileGenerator.kt   4색 셔플백 + 보드 미등장 색 3연속 배제 + 프리즘 확률 + 시드
    Rules.kt           규칙 v1 + Phase 2·3 고정 수치
    MiniJson.kt        의존성 없는 최소 JSON 파서
    HeuristicPlayer.kt / Simulator.kt / sim/SimulatorMain.kt   1,000판 자동 플레이 시뮬레이터(가위·새로고침 평가 포함)
  src/main/resources/stages.json
  src/test/kotlin/com/glassterra/core/     JUnit 4 테스트 96개
app/                                        Android 모듈 (Kotlin + Jetpack Compose + Material3)
  src/main/java/com/glassterra/app/
    MainActivity.kt / GlassTerraApp.kt      진입점, 홈 탭(퍼즐·온실·도감)·플레이 전환, BGM 전환, 토글, 일일 도전 진입
    ProgressStore.kt                        별·점수·물방울/씨앗·식물 6종 성장·온실 2곳 복원·부스터 재고·일일 기록·토글 (SharedPreferences)
    meta/Garden.kt                          온실 2곳(햇살·달빛) 정의·식물 6종·성장 비용(10/20/30)·복원 단계(8pt/단계)·해금 조건
    meta/DailyProgress.kt                   일일 도전 연속 클리어·보상 규칙 (순수 Kotlin, DailyProgressTest)
    meta/Boosters.kt                        부스터 표시 정보·물방울 충전 비용(10)·재고 상한(9)
    audio/BgmPlayer.kt                      MediaPlayer 무한 루프 BGM 2곡 (온실·퍼즐, ducking, 백그라운드 정지)
    game/Timeline.kt                        MoveResult(events) → 연출 큐(MoveTimeline), v2.9 타이밍 밴드 + 가위/새로고침 큐
    game/GameSession.kt                     GameEngine 연결, withFrameNanos 프레임 루프, 입력 처리, 가위 확인 바·일일 보상
    game/Fx.kt                              파편·파문·충격파 링·봉인 균열·태양꽃·프리즘·가위·새로고침 연출 모델
    ui/BoardArt.kt                          육각 기하, 유리 보드 프레임, 보석(베벨·스페큘러·층), 프리즘·봉인·태양꽃 그래픽
    ui/BoardCanvas.kt                       30칸 보드 단일 Canvas (v2.2·v2.6·v2.9 + 특수 타일/드래그 호버 + 가위 대상/연출)
    ui/TrayCanvas.kt                        하단 3슬롯 트레이 Canvas (탭 선택 + 드래그 시작 + 새로고침 빛 쓸기)
    ui/DragState.kt                         트레이→보드 드래그 고스트·호버 상태
    ui/GameScreen.kt / ResultOverlay.kt     HUD·힌트·태양꽃 버튼·부스터 바·가위 확인 바·프리즘 색 선택·일일/클리어/실패 팝업
    ui/StageSelectScreen.kt                 스테이지 1~20 선택 / 이어하기 / 오늘의 일일 도전 카드 / 부스터 충전 칩
    ui/HomeScreen.kt                        하단 탭(퍼즐·온실·도감)
    ui/GreenhouseScreen.kt / PlantArt.kt    온실 2곳(햇살·달빛 전환, 달빛 잠금 안내) + 식물 6종 4단계 Canvas + 물 주기·해금·복원
    ui/CodexScreen.kt                       식물 도감 (온실별 묶음, 발견/개화·단계·설명·획득 경로, 총 6종)
    audio/SfxPlayer.kt / Haptics.kt         SoundPool SFX 21종(가위·새로고침 포함) · Vibrator/VibratorManager 햅틱 3종
  src/main/res/raw/*.ogg                    합성 SFX 21개 + BGM 루프 2곡 (tools/generate_sfx.py · generate_bgm.py)
  src/main/res/drawable-nodpi/greenhouse_bg.webp      햇살 온실 배경 (AI 생성, tools/art/greenhouse_bg_raw.png)
  src/main/res/drawable-nodpi/moon_greenhouse_bg.webp 달빛 온실 배경 (AI 생성, tools/art/moon_greenhouse_bg_raw.png)
  src/test/java/.../MoveTimelineTest.kt     연출 타이밍·큐 재생 일치·부스터 큐 JUnit 12개
  src/test/java/.../meta/GardenTest.kt      온실 2곳·식물 6종 성장 비용·복원 단계·해금 JUnit 6개
  src/test/java/.../meta/DailyProgressTest.kt 일일 연속 클리어·보상·부스터 상수 JUnit 6개
  src/main/res/...                          아이콘(적응형 벡터), 테마, 문자열
tools/generate_sfx.py                       numpy 합성 + 스테레오 리버브 + ffmpeg(Vorbis) SFX 생성 스크립트
tools/generate_bgm.py                       tools/bgm_src/*.mp3 → 54초 무한 루프 OGG (eq-power 크로스페이드)
tools/bgm_src/*.mp3 · tools/art/*.png       BGM 원본(60초 인스트루멘탈) · 온실 배경 원본 이미지
docs/glass-terra-rules-v1.md               규칙 v1(1~17장) + Phase 2(18~22장) + Phase 3(23~27장)
docs/ci-build.yml                          `.github/workflows/build.yml` 로 복사해 쓰는 CI 워크플로 예시
```

## 실행

JDK 17과 Android SDK(플랫폼 android-36, build-tools 35.0.0)가 필요하다
(`JAVA_HOME`, `ANDROID_HOME` 또는 루트 `local.properties` 의 `sdk.dir`).

```bash
# 단위 테스트 + 1,000판 시뮬레이션 테스트 (core 96개)
./gradlew :core:test

# 1,000판 시뮬레이션 표만 따로 보기 (스테이지 1~20 × 1,000판 = 20,000판)
./gradlew :core:simulate
./gradlew :core:simulate -Pgames="500 2026 16"

# Phase 3: 코어 테스트 + 앱 타임라인/가든/일일 테스트(24개) + 디버그 APK 빌드
./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug -Duser.home=$HOME
# → app/build/outputs/apk/debug/app-debug.apk  (0.3.0-p3)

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
- **사운드·햅틱**: SoundPool SFX · Vibrator/VibratorManager 햅틱(배치·폭발·연쇄). 상단에서 SFX/햅틱 음소거 토글.
- **흐름**: 스테이지 선택/이어하기 → 플레이(스테이지·목표 진행도·남은 이동·점수·재시작·토글) →
  클리어 팝업(별 1~3·점수·보상·다음 스테이지/다시 하기) → 실패 팝업(사유·목표 진행도·즉시 재도전).
  별·최고 점수·물방울/씨앗은 기기에 저장. 스테이지 선택 화면의 "모든 스테이지 열기" 로 잠금을 풀고 바로 확인할 수 있다.

## Phase 1.5 + Phase 2 앱

- **드래그 앤 드롭**: 트레이 타일을 끌어 보드에 놓는다(손가락 위로 살짝 띄운 고스트 타일, 유효 칸 하이라이트+미리보기,
  보드 밖에서 놓으면 취소). 탭 선택 → 칸 탭 배치도 그대로 동작.
- **v2.2 그래픽 고도화**: 반투명 유리 보드 판넬·오목한 셀, 4색 보석(내부 그라데이션·베벨·스페큘러·스택 층),
  폭발 충격파 링·빛 번짐·강화 파편, 프리즘 무지갯빛 보석, 태양꽃 빛기둥, 봉인 유리 결정 테두리·균열.
- **사운드**: 스테레오 리버브를 입힌 합성 SFX + 54초 무한 루프 앰비언트 BGM 2곡(온실·퍼즐). 상단·홈에서 BGM/SFX/햅틱 토글.
- **Phase 2 콘텐츠**: 프리즘 타일(색 선택) · 태양꽃(연쇄 에너지 3칸 → 스택 즉시 폭발) · 봉인된 유리(폭발로 내구도 감소)
  + 스테이지 11~15. 하단 탭 **햇살 온실**(식물 3종 × 씨앗→새싹→봉오리→개화, 물방울로 성장, 씨앗으로 해금, 온실 복원 4단계)
  + **도감**(발견/개화·설명·획득 경로). 미소녀 캐릭터 없음.

## Phase 3 앱

- **부스터 2종 (v2.7 §3)**
  - **가지치기 가위**: 하단 부스터 바의 "가위" 버튼 → 정리할 스택 선택(봉인되지 않은 스택에 은빛 링) → **사용 전 확인 바**에서
    "정리" 확정 → 스택을 수량·색상과 관계없이 통째로 비운다. 봉인된 유리 칸은 불가(흔들림), **이동 횟수 소모 없음**,
    폭발·점수·목표 진행 없음. 은빛 X자 가위질 연출 + `sfx_scissors`.
  - **트레이 새로고침**: "새로고침" 버튼 → 트레이 3장이 새 타일로 즉시 교체(은빛 쓸기 연출 + `sfx_refresh`). 이동 소모 없음.
    사용 직후에는 잠기고(배지 "타일 배치 후") 다음 타일을 놓으면 풀린다(v2.7 §3.2).
  - **충전·보상**: 스테이지 선택 화면의 부스터 칩에서 물방울 10개로 1개 충전(재고 상한 9). 스테이지 16은 가위 1개,
    17은 새로고침 1개, 18·19는 둘 다 1개씩을 무료로 들고 시작하고, 16·17·20 첫 클리어는 부스터를 보상으로 준다.
  - 사용 횟수 배지·비활성 상태·전용 SFX 2종(총 21종) 포함.
- **일일 도전 (Daily Challenge)**
  - 스테이지 선택 화면 상단의 **"일일 도전" 카드**로 진입. 날짜(`YYYY-MM-DD`)에서 만든 고정 시드(FNV-1a 64)로
    하루 한 판이 정해지고, 고정 템플릿 4종(연쇄의 노래 · 봉인의 아침 · 프리즘 정원 · 온실지기의 도구)이 보드 대칭·색 변형과 함께 매일 돌아간다.
  - 하루 첫 클리어에만 보상: 물방울 20 + 3★ +5 + 연속 보너스(2일째 +5, 3일째 +10, 4일째부터 +15 상한),
    **3일 연속마다 씨앗 1개**. 같은 날 재도전은 최고 점수·별만 갱신. 빠진 날 페널티 없음.
  - 카드에 오늘 날짜·템플릿·연속 일수·오늘 클리어 여부·최고 점수/별 표시. 결과 팝업에 일일 보상·연속 일수 표시.
- **달빛 온실 + 식물 3종 (식물 총 6종)**
  - 하단 탭이 **"온실"** 로 바뀌고, 화면 상단에서 **햇살 온실 / 달빛 온실**을 오간다.
  - **달빛 온실**은 햇살 온실 복원 4단계(완전 복원)를 마치면 열린다(테스트용 "모든 스테이지 열기" 로도 열림). 잠겨 있으면
    해금 조건과 햇살 온실 복원 진행 바를 보여 준다.
  - 달빛 온실 전용 배경 `moon_greenhouse_bg.webp`(AI 생성, 인물 없음) + 새 식물 3종 Canvas 벡터 아트:
    **달빛 이끼**(일반, 열리면 바로) · **별빛 난초**(희귀, 씨앗 1개) · **수정 양치**(에픽, 씨앗 1개) — 모두 4단계 성장.
  - 스테이지 16~20 클리어로 달빛 온실 복원 포인트가 쌓이고(첫 클리어 2·재클리어 1, 8점마다 1단계, 최대 4단계), 단계마다 물방울 +10.
  - **도감**은 온실별 묶음(햇살 3종 · 달빛 3종, 총 6종)으로 발견/개화 현황·설명·획득 경로를 보여 준다.
- **스테이지 16~20**: 가위의 등장 · 새로고침의 바람 · 봉인의 정원 · 수정의 연쇄 · 달빛 온실의 문.
  부스터·프리즘·태양꽃·봉인 유리가 어우러지고, 20번이 챕터 3 마일스톤(최초 클리어 가위+1·새로고침+1·씨앗 1).

`./gradlew :core:test` 는 `SimulatorTest` 에서 스테이지 1~20 각 1,000판(20,000판)을 자동 플레이해
클리어율·평균 이동 수·막힘률·연쇄 발생률·Phase 2·3 기믹 지표를 표로 출력하고, 목표 커브 안에 들어오는지 검증한다.
`DailyChallengeTest` 는 28일치 일일 도전 × 100판(2,800판)을 추가로 검증한다.

| 구간 | 목표 클리어율 | 최종 (기본 시드 2026, 스테이지당 1,000판) |
|---|---|---|
| 스테이지 1~4 | 95% 이상 | 100% |
| 스테이지 5~8 | 80~90% | 83.1% ~ 86.0% |
| 스테이지 9~10 | 65~80% | 74.5% ~ 75.2% |
| 스테이지 11 (프리즘) | 80~92% | 87.3% |
| 스테이지 12 (태양꽃) | 70~92% | 75.0% |
| 스테이지 13~15 (봉인·종합) | 65~85% | 74.9% ~ 84.0% |
| 스테이지 16~20 (부스터·종합) | 70~88% | 71.2% ~ 87.7% |

- 스테이지 16~20 상세: 16 가위의 등장 74.9% · 17 새로고침의 바람 77.1% · 18 봉인의 정원 77.6% · 19 수정의 연쇄 87.7% · 20 달빛 온실의 문 71.2%.
- **모든 20개 스테이지 보드 막힘 0%.** 일일 도전 28일 평균 클리어율 81.5%(날짜별 64.0~100.0%), 보드 막힘 0%.
- 부스터 사용(판당, 시뮬레이터): 16번 가위 0.91회, 17번 새로고침 0.30회, 19번 새로고침 0.99회, 20번 새로고침 0.25회.

자세한 Phase 2·3 규칙·수치·밸런스 판단은 [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md) 18~27장을 본다.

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
- **부스터(Phase 3)**: 가위 = 스택 통째로 제거(봉인 불가·이동 소모 없음) / 새로고침 = 트레이 3장 교체(연달아 사용 불가·이동 소모 없음). 물방울 10개로 충전, 최초 클리어 보상.
- **일일 도전(Phase 3)**: 날짜 고정 시드·템플릿 4종, 하루 첫 클리어 물방울 20(+3★ 5·연속 보너스 최대 +15), 3일 연속마다 씨앗 1개.
- **물방울·씨앗**: 클리어 10 + 최초 클리어 10 + 별 3개 5 · 씨앗: 마일스톤(5·10·15·20) 최초 클리어 각 1

자세한 내용과 스테이지 1~20 최종 수치는 [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md) 를 본다.

## 메모

- `core` 는 Android 의존성이 전혀 없어 그대로 JVM 테스트·CLI 시뮬레이터·서버 도구·Android 앱(`app`)에서 돌아간다.
- `.github/workflows/` 는 아직 저장소에 없다. CI 에서 APK 를 받으려면 [`docs/ci-build.yml`](docs/ci-build.yml) 내용을
  `.github/workflows/build.yml` 로 추가하면 된다(JDK 17 + Android SDK 내장 러너에서 `:core:test :app:testDebugUnitTest :app:assembleDebug`,
  산출물 `app-debug.apk` 업로드).
- 메모리가 작은 컨테이너에서 `user.home` 이 비어 있으면 debug keystore 경로를 못 찾으니 `./gradlew ... -Duser.home=$HOME` 로 실행한다.
