# GLASS TERRA

> 퍼즐을 풀어 빛과 생명을 모으고, 나만의 유리 온실을 복원·성장시키는 힐링형 수집 퍼즐 (Android 우선)

이 저장소는 **Phase 0 (규칙 v1 확정 + 순수 Kotlin 코어 엔진 + JUnit + 1,000판 시뮬레이터)**,
**Phase 1 (손맛 확인용 P0 Android 앱 `app/`)**, **Phase 2 (드래그 앤 드롭 배치 · v2.2 유리 그래픽 고도화 · 앰비언트 BGM 2곡 + SFX 19종 · v2.7 특수 타일 3종(프리즘·태양꽃·봉인된 유리) · 햇살 온실 + 식물 3종 4단계 + 도감 · 스테이지 11~15)**,
**Phase 3 (v2.7 부스터 2종(가지치기 가위·트레이 새로고침) + 전용 SFX 2종 · 날짜 시드 일일 도전 + 연속 클리어 보상 · 달빛 온실 + 식물 3종 추가(총 6종) + 도감 확장 · 스테이지 16~20)**,
**Phase 4 (겨울 온실 + 식물 3종 추가(총 9종, 도감 완성) + 탭 인터랙션 · 스테이지 21~30 + 30,000판 시뮬레이션 · 업적 12종 + 물방울/씨앗 보상 · 실패 이어하기(+3이동, 물방울 15개, 판당 1회) · 설정 시트(BGM/SFX 켜기·끄기·볼륨) + SFX 3종)** 결과물이다.

- 규칙 전문(1~17장 규칙 v1 + 18~22장 Phase 2 + 23~27장 Phase 3 + 28~32장 Phase 4): [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md)
- 스테이지 1~30 데이터: [`core/src/main/resources/stages.json`](core/src/main/resources/stages.json)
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
    GameEngine.kt      상태 기계, 배치·프리즘 색 선택·태양꽃·봉인·가위·새로고침·이어하기(revive), 점수·별·보상, MoveResult(events)
    Booster.kt         Phase 3 부스터 종류 (SCISSORS · REFRESH)
    GameEvent.kt       v2.9 이벤트 14종 + Phase 3 BOOSTER_USED + 연출 강도(Level 1~4)
    StageConfig.kt     스테이지·목표·초기 타일·부스터/일일 필드 모델
    StageCatalog.kt    stages.json 로드·검증 (스테이지 1~30)
    DailyChallenge.kt  Phase 3 일일 도전 — 날짜(YYYY-MM-DD) 고정 시드 + 템플릿 4종 + 대칭/색 변형
    TileGenerator.kt   4색 셔플백 + 보드 미등장 색 3연속 배제 + 프리즘 확률 + 시드
    Rules.kt           규칙 v1 + Phase 2·3·4 고정 수치
    MiniJson.kt        의존성 없는 최소 JSON 파서
    HeuristicPlayer.kt / Simulator.kt / sim/SimulatorMain.kt   1,000판 자동 플레이 시뮬레이터(가위·새로고침 평가 포함)
  src/main/resources/stages.json            스테이지 1~30 (21~30 겨울 온실)
  src/test/kotlin/com/glassterra/core/      JUnit 4 테스트 101개 (Phase4Test 포함)
app/                                        Android 모듈 (Kotlin + Jetpack Compose + Material3)
  src/main/java/com/glassterra/app/
    MainActivity.kt / GlassTerraApp.kt      진입점, 홈 탭(퍼즐·온실·도감)·플레이 전환, BGM 전환, 토글, 설정/업적 시트, 업적 토스트
    ProgressStore.kt                        별·점수·물방울/씨앗·식물 9종 성장·온실 3곳 복원·부스터 재고·일일 기록·업적·볼륨 설정 (SharedPreferences)
    meta/Garden.kt                          온실 3곳(햇살·달빛·겨울) 정의·식물 9종·성장 비용(10/20/30)·복원 단계(8pt/단계)·해금 체인·탭 코멘트
    meta/DailyProgress.kt                   일일 도전 연속 클리어·보상 규칙 (순수 Kotlin, DailyProgressTest)
    meta/Boosters.kt                        부스터 표시 정보·물방울 충전 비용(10)·재고 상한(9)
    meta/Achievements.kt                    Phase 4 업적 12종 정의·진행도 판정·보상 합계 (순수 Kotlin, AchievementsTest)
    audio/BgmPlayer.kt                      MediaPlayer 무한 루프 BGM 2곡 (온실·퍼즐, ducking, 볼륨 배율, 백그라운드 정지)
    audio/SfxPlayer.kt / Haptics.kt         SoundPool SFX 24종(차임·업적·이어하기 포함) · Vibrator/VibratorManager 햅틱 3종
    game/Timeline.kt                        MoveResult(events) → 연출 큐(MoveTimeline), v2.9 타이밍 밴드 + 가위/새로고침 큐
    game/GameSession.kt                     GameEngine 연결, withFrameNanos 프레임 루프, 입력 처리, 가위 확인 바·일일 보상·이어하기·업적
    game/Fx.kt                              파편·파문·충격파 링·봉인 균열·태양꽃·프리즘·가위·새로고침 연출 모델, StageResult
    ui/BoardArt.kt                          육각 기하, 유리 보드 프레임, 보석(베벨·스페큘러·층), 프리즘·봉인·태양꽃 그래픽
    ui/BoardCanvas.kt                       30칸 보드 단일 Canvas (v2.2·v2.6·v2.9 + 특수 타일/드래그 호버 + 가위 대상/연출)
    ui/TrayCanvas.kt                        하단 3슬롯 트레이 Canvas (탭 선택 + 드래그 시작 + 새로고침 빛 쓸기)
    ui/DragState.kt                         트레이→보드 드래그 고스트·호버 상태
    ui/GameScreen.kt / ResultOverlay.kt     HUD·힌트·태양꽃 버튼·부스터 바·가위 확인 바·프리즘 색 선택·일일/클리어/실패 팝업·이어하기 버튼·새 업적
    ui/StageSelectScreen.kt                 스테이지 1~30 선택 / 이어하기 / 오늘의 일일 도전 카드 / 부스터 충전 칩 / 업적·설정 버튼
    ui/HomeScreen.kt                        하단 탭(퍼즐·온실·도감)
    ui/GreenhouseScreen.kt / PlantArt.kt    온실 3곳(햇살·달빛·겨울 전환, 잠금 안내, 탭 반짝임·한줄 코멘트) + 식물 9종 4단계 Canvas + 물 주기·해금·복원
    ui/CodexScreen.kt                       식물 도감 (온실별 묶음 3+3+3, 발견/개화·단계·설명·획득 경로, 총 9종)
    ui/SettingsSheet.kt                     Phase 4 설정 시트 (배경음악·효과음 켜기/끄기 + 볼륨 슬라이더, 햅틱)
    ui/AchievementsSheet.kt                 Phase 4 업적 시트(12종 진행도·보상) + 업적 토스트
    ui/Buttons.kt / Theme.kt / Labels.kt    유리 버튼·아이콘(트로피·톱니 포함)·테마·목표 문구
  src/main/res/raw/*.ogg                    유리 ASMR 효과음 키트 SFX 24개 + BGM 루프 2곡 (tools/render_kit_sfx.py · generate_bgm.py)
  src/main/res/drawable-nodpi/greenhouse_bg.webp         햇살 온실 배경 (AI 생성, tools/art/greenhouse_bg_raw.png)
  src/main/res/drawable-nodpi/moon_greenhouse_bg.webp    달빛 온실 배경 (AI 생성, tools/art/moon_greenhouse_bg_raw.png)
  src/main/res/drawable-nodpi/winter_greenhouse_bg.webp  겨울 온실 배경 (AI 생성, tools/art/winter_greenhouse_bg_raw.png, 인물 없음)
  src/test/java/.../MoveTimelineTest.kt     연출 타이밍·큐 재생 일치·부스터 큐 JUnit 12개
  src/test/java/.../meta/GardenTest.kt      온실 3곳·식물 9종 성장 비용·복원 단계·해금 체인 JUnit 8개
  src/test/java/.../meta/DailyProgressTest.kt 일일 연속 클리어·보상·부스터 상수 JUnit 6개
  src/test/java/.../meta/AchievementsTest.kt  업적 12종 판정·보상 JUnit 5개
tools/render_kit_sfx.py                     유리 ASMR 효과음 키트 HTML 의 Web Audio 합성 엔진을 헤드리스 Chromium OfflineAudioContext 로 렌더링 → SFX 24종 OGG (kit 에 없는 슬롯은 키트 음색으로 파생)
tools/generate_sfx.py                       (이전) numpy 합성 + 스테레오 리버브 SFX 생성 스크립트 — 현재 raw SFX 는 render_kit_sfx.py 결과물
tools/generate_bgm.py                       tools/bgm_src/*.mp3 → 54초 무한 루프 OGG (eq-power 크로스페이드)
tools/bgm_src/*.mp3 · tools/art/*.png       BGM 원본(60초 인스트루멘탈) · 온실 배경 원본 이미지 3장
docs/glass-terra-rules-v1.md               규칙 v1(1~17장) + Phase 2(18~22장) + Phase 3(23~27장) + Phase 4(28~32장)
docs/ci-build.yml                          `.github/workflows/build.yml` 로 복사해 쓰는 CI 워크플로 예시
```

## 실행

JDK 17과 Android SDK(플랫폼 android-36, build-tools 35.0.0)가 필요하다
(`JAVA_HOME`, `ANDROID_HOME` 또는 루트 `local.properties` 의 `sdk.dir`).

```bash
# 단위 테스트 + 1,000판 시뮬레이션 테스트 (core 101개)
./gradlew :core:test

# 1,000판 시뮬레이션 표만 따로 보기 (스테이지 1~30 × 1,000판 = 30,000판)
./gradlew :core:simulate
./gradlew :core:simulate -Pgames="500 2026 16"

# Phase 4: 코어 테스트 + 앱 타임라인/가든/일일/업적 테스트(31개) + 디버그 APK 빌드
./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug -Duser.home=$HOME
# → app/build/outputs/apk/debug/app-debug.apk  (0.4.0-p4)

# SFX(유리 ASMR 효과음 키트 HTML) · BGM 루프 다시 만들기
# (SFX: playwright + chromium + numpy + ffmpeg 필요)
python3 tools/render_kit_sfx.py --kit "/path/to/《글라스 테라 (Glass Terra)》 유리 ASMR 효과음 키트.html"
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
- **사운드**: 유리 ASMR 효과음 키트(유리·오크 타격음 + 온실 리버브, 햇살 온실 C 메이저 펜타토닉)의 Web Audio 합성음을 OfflineAudioContext 로 렌더링한 SFX 24종 + 54초 무한 루프 앰비언트 BGM 2곡(온실·퍼즐). 상단·홈에서 BGM/SFX/햅틱 토글.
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
- **일일 도전 (Daily Challenge)**
  - 스테이지 선택 화면 상단의 **"일일 도전" 카드**로 진입. 날짜(`YYYY-MM-DD`)에서 만든 고정 시드(FNV-1a 64)로
    하루 한 판이 정해지고, 고정 템플릿 4종(연쇄의 노래 · 봉인의 아침 · 프리즘 정원 · 온실지기의 도구)이 보드 대칭·색 변형과 함께 매일 돌아간다.
  - 하루 첫 클리어에만 보상: 물방울 20 + 3★ +5 + 연속 보너스(2일째 +5, 3일째 +10, 4일째부터 +15 상한),
    **3일 연속마다 씨앗 1개**. 같은 날 재도전은 최고 점수·별만 갱신. 빠진 날 페널티 없음.
- **달빛 온실 + 식물 3종**
  - 하단 탭이 **"온실"** 로 바뀌고, 화면 상단에서 온실을 오간다. 달빛 온실은 햇살 온실 복원 4단계(완전 복원)를 마치면 열린다(테스트용 "모든 스테이지 열기" 로도 열림).
  - 달빛 온실 전용 배경 `moon_greenhouse_bg.webp`(AI 생성, 인물 없음) + 식물 3종 Canvas 벡터 아트:
    **달빛 이끼**(일반, 열리면 바로) · **별빛 난초**(희귀, 씨앗 1개) · **수정 양치**(에픽, 씨앗 1개) — 모두 4단계 성장.
  - 스테이지 16~20 클리어로 달빛 온실 복원 포인트가 쌓이고(첫 클리어 2·재클리어 1, 8점마다 1단계, 최대 4단계), 단계마다 물방울 +10.

## Phase 4 앱

- **겨울 온실 + 식물 9종 도감 완성 (v2.3 테마: 눈과 얼음, 크리스털 장식)**
  - 온실 화면 상단 탭이 **햇살 온실 / 달빛 온실 / 겨울 온실** 3곳이 된다. **겨울 온실**은 달빛 온실 복원 4단계(완전 복원)를 마치면 열린다
    (테스트용 "모든 스테이지 열기" 로도 열림). 잠겨 있으면 해금 조건과 앞 온실의 복원 진행 바를 보여 준다.
  - 겨울 온실 배경 `winter_greenhouse_bg.webp`(AI 생성, 인물 없음) + 식물 3종 Canvas 벡터 아트:
    **서리 소나무**(일반, 열리면 바로) · **고드름 초롱**(희귀, 씨앗 1개) · **얼음 수련**(에픽, 씨앗 1개) — 모두 4단계 성장.
  - 스테이지 21~30 클리어로 겨울 온실 복원 포인트가 쌓인다(첫 클리어 2·재클리어 1, 8점마다 1단계, 최대 4단계, 단계마다 물방울 +10).
  - **도감**은 햇살 3종 · 달빛 3종 · 겨울 3종(총 9종)으로 늘어나고, 9종을 모두 개화하면 "도감 완성!".
- **온실 탭 인터랙션**
  - 온실의 식물을 탭하면 탭한 자리에서 **별·빛 입자 16개**가 1.5초 동안 퍼져 오르고, **유리 차임 `sfx_chime`**(탭마다 음높이가 조금씩 달라짐)과 함께
    장면 위쪽에 **도감 한 줄 코멘트** 말풍선이 2.6초 동안 뜬다(식물마다 3개 코멘트를 돌아가며 보여 줌).
- **업적 12종 + 보상**
  - 첫 폭발 · 첫 연쇄 · 3연쇄 · 첫 개화 · 도감의 절반(5종 발견) · 식물 도감 완성(9종 개화, 씨앗 +1) · 온실 첫 복원 · 온실 한 곳 완전 복원 ·
    일일 도전 3일 연속(씨앗 +1) · 스테이지 20 클리어 · 스테이지 30 클리어(씨앗 +1) · 별 수집가(별 30개).
    달성하면 물방울(+10~30)·씨앗 보상을 **한 번만** 지급한다.
  - 스테이지 선택 화면 헤더의 **트로피 버튼**으로 업적 시트(달성 n/12, 진행도·보상)를 열 수 있고,
    게임 결과 팝업과 상단 토스트로 새로 달성한 업적을 알려 준다.
- **실패 이어하기 (Revive)**
  - 이동 소진으로 실패했을 때 실패 팝업에 **"물방울 15개로 이어하기 · 이동 +3회 · 판당 1회"** 버튼이 나타난다(물방울이 부족하거나 이미 쓴 판이면 안내 문구).
  - 보드 막힘 실패는 이동을 더 줘도 둘 곳이 없으므로 이어할 수 없다. 점수·진행도·부스터·보드 상태는 그대로 이어진다.
- **설정 시트 (v2.9 §12 · v2.2 §17)**
  - **배경음악 켜기/끄기 + 볼륨 슬라이더(0~100%, 5% 단위)** · **효과음 켜기/끄기 + 볼륨 슬라이더 + 미리 듣기** · **햅틱 켜기/끄기**.
  - 스테이지 선택 화면 바닥의 톱니바퀴 버튼, 온실·도감 헤더의 톱니바퀴 버튼으로 연다. 값은 기기에 저장되며 기기 볼륨과 별개다.
- **스테이지 21~30**: 서리의 첫걸음 · 고드름 꽃 · 눈보라의 가위 · 얼음 정원의 바람 · 서리꽃의 시험 · 설원의 가지치기 · 눈결정 프리즘 · 겨울 정원의 연쇄 · 얼어붙은 미로 · 겨울 온실 완성.
  프리즘·태양꽃·봉인 유리·가위·새로고침이 단계적으로 조합되고, 30번이 챕터 4 마일스톤(최초 클리어 가위+1·새로고침+1·씨앗 1).
- **SFX 3종 추가(총 24종)**: `sfx_chime`(식물 탭 유리 차임) · `sfx_achieve`(업적 달성 아르페지오) · `sfx_revive`(이어하기 차임).
- 외부 광고 SDK 없음 · 미소녀 캐릭터·인물 없음 · 로컬 완결형.

`./gradlew :core:test` 는 `SimulatorTest` 에서 스테이지 1~30 각 1,000판(30,000판)을 자동 플레이해
클리어율·평균 이동 수·막힘률·연쇄 발생률·Phase 2·3·4 기믹 지표를 표로 출력하고, 목표 커브 안에 들어오는지 검증한다.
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
| 스테이지 21~30 (겨울 온실·종합) | 65~88% | 68.5% ~ 81.5% |

- 스테이지 21~30 상세: 21 서리의 첫걸음 79.5% · 22 고드름 꽃 74.9% · 23 눈보라의 가위 74.9% · 24 얼음 정원의 바람 79.7% · 25 서리꽃의 시험 69.5% ·
  26 설원의 가지치기 76.6% · 27 눈결정 프리즘 69.3% · 28 겨울 정원의 연쇄 81.5% · 29 얼어붙은 미로 76.9% · 30 겨울 온실 완성 68.5%.
- **모든 30개 스테이지 보드 막힘 0%.** 일일 도전 28일 평균 클리어율 81.5%(날짜별 64.0~100.0%), 보드 막힘 0%.
- 21~30 기믹 사용(판당, 시뮬레이터): 21 프리즘 1.78·봉인 1.99 / 22 태양꽃 1.00 / 23 가위 0.91 / 24 새로고침 0.30·태양꽃 1.00 /
  25 봉인 2.00·태양꽃 1.00·새로고침 1.00 / 26 봉인 1.97 / 27 프리즘 2.03·태양꽃 1.00 / 28 봉인 2.00·연쇄 100% /
  29 가위 1.00·봉인 1.99 / 30 봉인 2.00·태양꽃 1.06·새로고침 0.24·프리즘 1.10.

자세한 Phase 2·3·4 규칙·수치·밸런스 판단은 [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md) 18~32장을 본다.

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
- **이어하기(Phase 4)**: 이동 소진 실패 시 물방울 15개로 이동 +3회(판당 1회, 보드 막힘 실패는 불가).
- **업적(Phase 4)**: 12종, 달성 시 물방울·씨앗 보상을 1회만 지급.
- **물방울·씨앗**: 클리어 10 + 최초 클리어 10 + 별 3개 5 · 씨앗: 마일스톤(5·10·15·20·30) 최초 클리어 각 1 + 업적 보상

자세한 내용과 스테이지 1~30 최종 수치는 [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md) 를 본다.

## 메모

- `core` 는 Android 의존성이 전혀 없어 그대로 JVM 테스트·CLI 시뮬레이터·서버 도구·Android 앱(`app`)에서 돌아간다.
- `.github/workflows/` 는 아직 저장소에 없다. CI 에서 APK 를 받으려면 [`docs/ci-build.yml`](docs/ci-build.yml) 내용을
  `.github/workflows/build.yml` 로 추가하면 된다(JDK 17 + Android SDK 내장 러너에서 `:core:test :app:testDebugUnitTest :app:assembleDebug`,
  산출물 `app-debug.apk` 업로드).
- 메모리가 작은 컨테이너에서 `user.home` 이 비어 있으면 debug keystore 경로를 못 찾으니 `./gradlew ... -Duser.home=$HOME` 로 실행한다.
