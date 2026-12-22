# GLASS TERRA R2 — 비주얼 버티컬 슬라이스 (v1.0.0-rc6, versionCode 17)

- **작성일**: 2026-12-22 (Asia/Seoul)
- **단계**: R2 — 밝은 반투명 유리 + 크림·에메랄드·금빛 톤 3화면(로비·퍼즐·온실) 통일 · 1차 노출 범위 축소 · 스테이지 1~3 손가락 스포트라이트 가이드 · 폭발/연쇄 여운 보강 · APK 빌드
- **기준**: `docs/glass-terra-r0-decisions.md`(R0 결정 4가지), `docs/glass-terra-r1-design.md`(스테이지 1~10 재설계), `/workspace/scratch/glass_terra_audit_report.md` §6-3 목업 ①②③, `/workspace/downloads/glass-terra-r2-preview.png`
- **검증 명령**: `./gradlew :core:test :app:testDebugUnitTest assembleDebug` — 코어 112개 · 앱 155개 통과, `downloads/glass-terra-r2-debug.apk` (20,127,952 bytes, versionCode 17 / versionName 1.0.0-rc6)

---

## 1. 1차 버티컬 슬라이스 범위 (데이터 삭제 없음)

R0 결정 3대로 UI에는 **햇살 온실 1곳 · 식물 3종(햇살 고사리·이슬방울 종·유리 백합) · 스테이지 1~10**만 노출한다.
`VerticalSlice`(순수 Kotlin)가 노출 여부의 단일 기준이다.

| 대상 | 1차 노출 | 보존 처리 |
|---|---|---|
| 스테이지 | 1~10 | 11~30 은 `stages.json` 그대로 유지. 스테이지 목록 시트에 `COMING SOON` 배너 1장(가을·달빛·겨울 온실 · 스테이지 11~30)만 표시, `다음 스테이지`는 10번에서 멈춘다 |
| 온실 | 햇살 온실 | 가을·달빛·겨울 온실 정의·복원 단계 이름·배경 이미지·장식 슬롯·BGM 모두 유지. 로비 돔 캐러셀 양옆에 흐린 `COMING SOON` 돔으로만 표시, 온실 탭 칩은 `🔒 가을/달빛/겨울 + COMING SOON` 잠금 |
| 식물 | 햇살 3종 | 나머지 9종(`Garden.PLANTS` 12종) 유지. 도감은 햇살 3종만 표시 + `COMING SOON · 가을·달빛·겨울 온실 식물 9종` 안내 |
| 일일 도전 | 유지 | 데이터·4온실 날짜 순환 함수(`puzzleChapterForDailyDate`)는 보존. 1차에서는 배경을 햇살 온실(`r2PuzzleChapterOf`)로 재생 |

- `unlockAll`(테스트용 전체 열기)은 남아 있지만 UI 목록·온실 칩은 1차 범위 밖 항목을 열지 않는다.
- 삭제된 파일·리소스 없음: `app/src/main/res/**`(drawable·raw·values) 변경 0건.

## 2. 세 화면 공통 아트 방향 (R2 토큰)

`Theme.kt`의 `R2` 객체가 단일 아트 토큰이다(기존 `GT` 다크 팔레트는 호환을 위해 값 유지).

- **놀이터(보드·트레이)**: 밝은 프로스트 유리 `#FDFFFE → #D2ECE1`, 흰 림 + 연민트(`#9AD6C5`/`#6FBFA9`) 테두리
- **정보 패널**: 짙은 에메랄드 유리(`#3D806A → #0D4036`) + 금빛(`#FFE9A8`) 테두리
- **카드·버튼·강조**: 크림(`#FFFCF2`/`#EFF6EC`) + 에메랄드(`#1E8A6E`) + 금빛 1종(`#D9B25C`)

### 로비 (`StageSelectScreen.kt`)
- 상단 HUD(딥그린·금빛 배지 + `?`·소리·⚙·🏆)와 로고 사이에 여백을 두어 겹침 제거, 로고 34sp로 정리
- 중앙에 **햇살 온실 돔 1개 집중**(3단 캐러셀의 화살표 제거) — 양옆에는 가을·달빛 돔이 0.62배·42% 불투명으로 물러나고 `COMING SOON` 배지만
- 이름표(`Sunny Greenhouse`)와 `⭐ n/30` 배지 유지, `PLAY · STAGE N` 버튼(78dp) 유지, 보조 버튼 `일일 도전`·`스테이지` 유지
- 하단 탭(퍼즐·온실·도감)은 기존 크림 유리 바 그대로

### 퍼즐 (`PuzzleBackdrop.kt` · `BoardArt.kt` · `BoardCanvas.kt` · `TrayCanvas.kt` · `GameScreen.kt`)
- 배경: 어두운 딥 틴트(0.64~0.68) 제거 → 밝은 크림·민트 워시(0.26~0.30) + 은은한 빛줄기·빛가루·옅은 비네트
- 보드 프레임: 오크 나무 → 밝은 금빛·크림 황동 림 + 밝은 프로스트 유리 판 + 흰 유리 림
- 빈 칸: 밝은 프로스트 유리(흰 민트빛) + 흰 림 + 연민트 테두리, 강조 칸은 에메랄드 맥동
- 트레이: 밝은 크림·금빛 나무 받침 + 밝은 프로스트 유리 독·홈
- 상단 바·HUD(목표 배지·남은 이동·점수)·부스터·태양꽃 버튼: 크림·에메랄드·금빛 유리로 통일, `?`·다시 시작 아이콘도 밝은 크림 버튼
- **콤보 전용 띠**를 HUD와 보드 사이(38dp)에 두고 `BLAST! / 2 COMBO! / 3 COMBO! / MEGA CHAIN` 말풍선을 그곳에 작게 띄운다 → 타일을 가리지 않는다
- `STAGE CLEAR!` 결과 팝업은 기존 불투명 크림 카드·스크림 0.68 그대로 유지(`ResultOverlayTuning` 변경 없음)
- 타일 4색(산호·민트·블루·골드)과 `gem_*.webp` 3D 보석 에셋은 그대로 사용(밝은 판 위에서 대비 유지)

### 온실 (`GreenhouseScreen.kt`)
- 장면 밝기·채도 하한 상향: 복원 0/4에서도 채도 0.72·밝기 0.93(기존 0.50·0.84), 안개 오버레이 0.34 → 0.12, 상하 그늘 대폭 축소 → 밝은 유리 온실 구조가 보인다
- 장면 위 **복원 진행 띠**: `복원 n/4 · 단계 이름` 4칸 게이지 + `다음: <복원 시설>` (장면 안 상단 고정)
- 헤더 아래 **보상→성장 연결 띠**: `퍼즐 클리어 → 💧 → 물 주기 | 물 줄 수 있어요 · 햇살 고사리` (또는 `다음 성장까지 💧N`)
- 화분 3그루: 선택된 화분 글로우 유지, 이름 아래 4단계 미니 게이지 + 다음 성장 비용 `💧N`
- 상세 카드: 4단계 점 → 아이콘·게이지 중심 진행 + `다음 봉오리 · 💧20` 표시, 물 주기 버튼 비용·결과 유지
- 결과 팝업(`ResultOverlay.kt`): 클리어 보상 배지 아래 `물 줄 수 있어요 · <식물> | 온실 가기 ›` 한 줄 연결(키울 수 있을 때만 탭 가능, 누르면 온실 탭으로)
- 도감(`CodexScreen.kt`): 햇살 3종만 표시 + `COMING SOON` 안내

## 3. 스테이지 1~3 인게임 손가락 스포트라이트 가이드

R0 결정 2대로 `HowToPlaySheet` 자동 팝업을 없앴다(`?` 버튼 참고서로만 유지).

- 순수 모델 `meta/SpotlightGuide.kt`: 단계·한 줄 문구·완료 판정·손가락 목표(트레이 슬롯 + 보드 칸) 선택
- `meta/TutorialGuide.kt`의 `tutorial_seen` 저장은 그대로 두고, 가이드 전용 키 `spot_*`를 `ProgressStore`에 추가

| 스테이지 | 단계 | 한 줄 문구 | 손가락이 가리키는 곳 |
|---:|---|---|---|
| 1 | `STAGE1_PLACE` | 트레이 타일을 같은 색 칸으로 끌어다 놓아요 | 가장 큰 같은 색 스택(없으면 첫 빈 칸) + 그 색 트레이 슬롯 |
| 1 | `STAGE1_EXPLODE` | 같은 색 10개를 채우면 팡! 터져요 | 9개 스택과 그 색 트레이 슬롯 |
| 2 | `STAGE2_ORDER` | 트레이 3장은 원하는 순서로 놓아요 | 가장 큰 스택 + 그 색 트레이 슬롯 |
| 3 | `STAGE3_FILL` | 8을 먼저 9로 채운 뒤 옆 9를 터뜨려요 | 옆에 9가 있는 8칸 + 그 색 트레이 슬롯 |
| 3 | `STAGE3_CHAIN` | 터뜨리면 파문이 번져 연쇄! (+1) | 9-9 쌍에서 터뜨릴 9칸 + 그 색 트레이 슬롯 |

- 연출(`GameScreen.kt`의 `SpotlightGuideOverlay`): 스크림 위 강조 사각형(트레이 슬롯·보드 칸)을 도려 내 밝히고 금빛 맥동 링, 손가락이 트레이에서 보드로 반복 이동하며 탭 파문, 한 줄 알약 + `건너뛰기` 버튼
- **입력을 막지 않는다**: 오버레이 Canvas는 터치를 소비하지 않고 `건너뛰기` 칩만 클릭 가능
- **다시 뜨지 않음**: 행동 완료(`movesPlayed ≥ 1`, 첫 폭발, 연쇄 1회) 시 `spot_*` 저장, `건너뛰기`·뒤로가기·다음 스테이지로 가면 해당 스테이지 단계 모두 완료 처리. 설정의 `퍼즐 가이드 다시 보기`로 초기화(또는 앱 데이터 삭제)하면 다시 뜬다
- 일일 도전에는 표시하지 않는다

## 4. 폭발/연쇄 여운 보강 (afterglow)

- `AfterglowTiming.AFTERGLOW_MS = 640ms` (0.45~0.7초 범위), `BUBBLE_START_IN = 0.5`, `BUBBLE_MIN_LINGER_MS = 560ms`
- `GameSession.finishTimeline()`에서 `buildAfterglow(...)`로 **타임라인 종료 순간 살아 있는** 파편·반짝임·충격파 링·플로터·임팩트 플래시·콤보 말풍선·연쇄 플래시만 스냅샷으로 남긴다 → `clearFx()` 뒤에도 `BoardCanvas`/`ComboOverlay`가 벽시계(`clock.nowMs`)로 이어서 그린다. 다음 수를 두면(`startPlayback → clearFx`) 즉시 지워진다
- 콤보 말풍선은 여운 시작 시점에 50% 진행 상태에서 이어져 최소 560~640ms 더 머문 뒤 사라진다(연쇄 중 다음 폭발이 와도 새 등급 말풍선으로 이어짐)
- 파티클 수명 연장(기존 계약·상한 유지): 유리 파편 440~650ms, 빛 입자 410~570ms, 프리즘 별가루 420~560ms, v16 스파클·슬리버 450~640ms, 연쇄 황금·무지개 스파크 460~620ms
- `busy`는 타임라인 종료와 함께 false — 여운이 그리는 동안에도 플레이어 입력을 막지 않는다
- `BoardSpriteCache`는 변경 없이 그대로 사용(파티클·여운은 캐시 스프라이트를 쓰지 않고 기존 draw 경로 재사용)

## 5. 변경 파일

| 파일 | 변경 |
|---|---|
| `app/build.gradle.kts` | `versionCode 17`, `versionName "1.0.0-rc6"` |
| `app/.../meta/VerticalSlice.kt` | **신규** — 1차 노출 범위(스테이지 1~10 · 햇살 온실 · 식물 3종) |
| `app/.../meta/SpotlightGuide.kt` | **신규** — 스포트라이트 단계·완료 판정·손가락 목표 모델 |
| `app/.../meta/GrowthLink.kt` | **신규** — 보상→성장 연결 모델·문구 |
| `app/.../ProgressStore.kt` | `spot_*` 완료 키·전체 건너뛰기·초기화 |
| `app/.../game/Fx.kt` | `AfterglowFx`·`AfterglowTiming`·`buildAfterglow` · 파티클 수명 연장 |
| `app/.../game/ComboFx.kt` · `V16Juice.kt` | 연쇄 스파크·v16 스파클 수명 연장 |
| `app/.../game/GameSession.kt` | `movesPlayed`·`afterglow` 스냅샷·`nextStageOrNull` 1~10 제한·`guideProgress()` |
| `app/.../ui/Theme.kt` | `R2` 아트 토큰 |
| `app/.../ui/PuzzleBackdrop.kt` | 밝은 워시(0.26~0.30)·`r2PuzzleChapterOf` |
| `app/.../ui/BoardArt.kt` · `BoardSpriteCache.kt` · `BoardCanvas.kt` | 프로스트 유리 칸·금빛 유리 프레임·밝은 앰비언트·여운 패스 |
| `app/.../ui/TrayCanvas.kt` | 밝은 크림·금빛 트레이 + 프로스트 홈 |
| `app/.../ui/GameScreen.kt` | 밝은 HUD·콤보 전용 띠·`SpotlightGuideOverlay`·여운 tick 연결 |
| `app/.../ui/ComboOverlay.kt` | `anchorCenter`·`compact` 모드 |
| `app/.../ui/StageSelectScreen.kt` | 햇살 돔 중심 허브·`COMING SOON` 돔/배너·버전 문구 |
| `app/.../ui/GreenhouseScreen.kt` | 밝은 장면·복원 띠·성장 연결 띠·화분 게이지·온실 칩 잠금 |
| `app/.../ui/ResultOverlay.kt` | 성장 연결 한 줄·다음 스테이지 1~10 제한 |
| `app/.../ui/CodexScreen.kt` | 햇살 3종 + `COMING SOON` 안내 |
| `app/.../ui/SettingsSheet.kt` · `GlassTerraApp.kt` | 가이드 다시 보기·자동 HowTo 팝업 제거·일일 배경 햇살 고정 |
| 테스트 | **신규** `VerticalSliceTest`·`SpotlightGuideTest`·`GrowthLinkTest`·`AfterglowTest`·`R2VisualTest` / `PuzzleChapterTest` 딥 틴트 범위를 R2 밝은 워시 범위로 갱신 |

## 6. 검증 결과 (구분)

- **구현 완료**: 위 파일·기능 전부.
- **자동 테스트 통과**: `:core:test` 112개 · `:app:testDebugUnitTest` 155개(기존 133 + 신규 22) 실패 0.
- **빌드**: `assembleDebug` 성공 → `/workspace/downloads/glass-terra-r2-debug.apk` (20,127,952 bytes, `com.glassterra.app` versionCode 17 / versionName 1.0.0-rc6, minSdk 26 · targetSdk 36).
- **보존 확인**: `StageCatalog` 30개(11~30 제목·목표·이동 수 유지), `Garden.GREENHOUSES` 4곳, `Garden.PLANTS` 12종, 리소스 파일 변경 0건 — `VerticalSliceTest`로 고정.
- **실제 기기 미확인**: 60fps 체감(특히 여운 640ms 구간), 터치·스포트라이트 손가락 감각, 밝은 보드에서의 타일 수치 가독성, 밝은 온실·로비의 대비/가림, 온실 성장→복원 재미 체감, 사운드 밸런스(여운 구간 소리 중첩), R2 토큰 실화면 색감은 폰에서 확인 필요.
