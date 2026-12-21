# GLASS TERRA

> 퍼즐을 풀어 빛과 생명을 모으고, 나만의 유리 온실을 복원·성장시키는 힐링형 수집 퍼즐 (Android 우선)

이 저장소는 **Phase 0 (규칙 v1 확정 + 순수 Kotlin 코어 엔진 + JUnit + 1,000판 시뮬레이터)**,
**Phase 1 (손맛 확인용 P0 Android 앱 `app/`)**, **Phase 2 (드래그 앤 드롭 배치 · v2.2 유리 그래픽 고도화 · 앰비언트 BGM 2곡 + SFX 19종 · v2.7 특수 타일 3종(프리즘·태양꽃·봉인된 유리) · 햇살 온실 + 식물 3종 4단계 + 도감 · 스테이지 11~15)**,
**Phase 3 (v2.7 부스터 2종(가지치기 가위·트레이 새로고침) + 전용 SFX 2종 · 날짜 시드 일일 도전 + 연속 클리어 보상 · 달빛 온실 + 식물 3종 추가(총 6종) + 도감 확장 · 스테이지 16~20)**,
**Phase 4 (겨울 온실 + 식물 3종 추가(총 9종, 도감 완성) + 탭 인터랙션 · 스테이지 21~30 + 30,000판 시뮬레이션 · 업적 12종 + 물방울/씨앗 보상 · 실패 이어하기(+3이동, 물방울 15개, 판당 1회) · 설정 시트(BGM/SFX 켜기·끄기·볼륨) + SFX 3종)**,
**Phase 5 (v2.3 4온실 순서 햇살 → 가을 → 달빛 → 겨울 — 가을 온실 배경·식물 3종 추가로 총 12종 도감 완성 · 스테이지별 복원 포인트 매핑 1~10 햇살 · 11~15 가을 · 16~20 달빛 · 21~30 겨울 · 업적 "도감의 절반" 6종·"도감 완성" 12종 기준 갱신)**,
**Phase 6 (v2.2 비주얼 퀄리티 업그레이드 — 식물 12종 보태니컬 일러스트 에셋 `plant_{id}.webp` + 성장 4단계 연동 · 퍼즐 보드·트레이·HUD·팝업·온실의 반투명 유리+따뜻한 오크 나무 UI · 보석 타일 입체 베벨/스페큘러/프리즘 빛 번짐 · 온실 God rays·오크 선반 · 스테이지 11~15 가을 온실 제목 정리)**,
**Phase 7 (v2.10 통합 — 별 2·3개 점수 기준 현실화(시뮬레이터 클리어 분포 P25~35/P65~75) · BGM 4곡(퍼즐 전용 + 메뉴·햇살/가을/달빛·겨울 온실, `-21 dBFS` 정규화 OGG 루프) · 온실 꾸미기(장식 스냅 슬롯 4곳 × 기본/유리/오크 3스타일, 복원 1~4단계 해금, 밝은 유리 꾸미기 시트·로컬 저장))**, **v0.8.0-guide (실기기 테스트 반영 — BGM 트랙 전환 버그 수정(`BgmTrackState`) · 밝은 유리 게임 설명 시트 `HowToPlaySheet` + 상단 `?` 버튼 + 첫 스테이지 1 진입 1회 자동 팝업(`tutorial_seen`))**, **v0.8.1-ui (Galaxy S21 실기기 녹화 영상에서 확인된 UI 겹침·잘림 4가지 수정 — `GlassButton` 최소 높이(`heightIn`)+부제 말줄임 · 스테이지 선택 상단 부제/부스터 충전 칩(물방울 아이콘+`+10`)/하단 버전 문구 세로 배치 · 온실 장면 박스 300dp 확장+전체 세로 스크롤+복원 단계 이름 패널 이동 · 플레이 힌트 2줄(`minLines = 2`))**, **v0.9.0-visual (v10 대형 비주얼·이펙트 업그레이드 — 타일 선택 시 빈 칸 발광 정리·드래그 호버만 밝게 · 온실 장식 4종 보태니컬 일러스트 에셋화(`deco_{slot}.webp`)·3스타일 틴트 · 복원 1→4단계 안개→햇살/채도/꽃잎 시각 변화 · 크리스탈 폭발 `Plus` 가산광 플레어·다면 유리 파편·회전 프리즘 스펙트럼 링)**, **v0.9.5-art (v11 퍼즐 화면 아트 업그레이드 — 챕터별 온실 배경 레이어+딥 틴트(alpha 0.64~0.68)·빛줄기·부유 빛가루 · 보드 프레임 곡면 유리 광택+네 모서리 보태니컬 잎사귀·덩굴 장식 · 유리 타일 45도 스페큘러 아크·깊은 내포물/카우스틱·하단 림라이트 · 트레이 오목한 유리 받침 홈 · 클리어 팝업 `스테이지 목록` 말줄임 수정+`온실 가기` 안내 칩)**, **v1.0.0-rc1 (v12 대형 아트·콤보·온실 리뉴얼 — 연쇄 콤보 풀 이펙트(화면 미세 흔들림 · 화면 가장자리 햇살/프리즘 글로우 플래시 · `2연쇄! ✨`/`3연쇄! 🌈`/`대폭발! xN 💎` 플로팅 콤보 텍스트 · 황금/무지개 연쇄 스파크) · v2.10 화사한 크림·유리·금빛 톤 전면 리뉴얼(`Sunlit` 팔레트 · `GLASS TERRA` 보태니컬 엠블럼 배너 · 반투명 크림 유리 카드 + 금빛/황동 테두리 · 밝은 유리 내비게이션 바 · 결과/설정/업적/프리즘 팝업 크림 톤) · 온실 메인 무대 화면 55%+ 확장(380~640dp) + 물 주기 물방울·금빛 성장 이펙트·성장 토스트 · 일일 도전 헤더 제목 잘림 수정)**, **v1.0.0-rc2 (v13 스토어게임 아트·허브·미니멀 리뉴얼 — `v2.2` 메인 온실 허브 첫 화면(`lobby_conservatory_bg` 풀 블리드 일러스트 + 유리 돔 테라리움 4종 `dome_{sunlit,autumn,moonlit,winter}.webp` 챕터 전환 + 큰 `PLAY · STAGE N` 버튼 + `📅 일일 도전`·`🗺 스테이지` 원형 버튼, 1~30 목록은 시트로) · 퍼즐 화면 상시 안내 문장 제거·목표 `💥 0/2`/`🌈 0/2`·부스터 `✂️ 0`/`🔄 0` 아이콘+숫자 배지화 · 클리어 팝업 `STAGE CLEAR!` + 별 3개 + `clear_dome.webp` 빛나는 유리 돔 꽃 + 보상 배지 `⭐`·`💧`·`🌱` 2~3개만(영수증·긴 문장 제거) + `다음 스테이지`·`다시`·`목록`·`온실` 버튼 · 온실 `💧`·`🌱`·`✨` 배지·중복 카드 제거 · 도감 아이콘 배지·문장 축소)** 결과물이다.

- 규칙 전문(1~17장 규칙 v1 + 18~22장 Phase 2 + 23~27장 Phase 3 + 28~32장 Phase 4 + 33~36장 Phase 5 + 37장 Phase 6 + 38장 Phase 7 + 39장 v0.8.0-guide + 40장 v0.8.1-ui + 41장 v0.9.0-visual + 42장 v0.9.5-art + 43장 v1.0.0-rc1 + 44장 v1.0.0-rc2): [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md)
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
  src/test/kotlin/com/glassterra/core/      JUnit 4 테스트 102개 (Phase4Test · 별 기준 검증 포함)
app/                                        Android 모듈 (Kotlin + Jetpack Compose + Material3)
  src/main/java/com/glassterra/app/
    MainActivity.kt / GlassTerraApp.kt      진입점, 홈 탭(퍼즐·온실·도감)·플레이 전환, BGM 전환, 토글, 설정/업적 시트, 업적 토스트, v11 퍼즐 배경 레이어·온실 가기 이동, v12 상태줄·내비바 아이콘 동적 전환
    ProgressStore.kt                        별·점수·물방울/씨앗·식물 12종 성장·온실 4곳 복원·부스터 재고·일일 기록·업적·볼륨 설정·꾸미기 장식 상태(SharedPreferences)
    meta/Garden.kt                          온실 4곳(햇살·가을·달빛·겨울) 정의·식물 12종·성장 비용(10/20/30)·복원 단계(10스테이지 챕터 8pt·5스테이지 챕터 4pt/단계)·해금 체인·탭 코멘트·장식 스냅 슬롯 4곳(벤치·분수·랜턴·아치 × 기본/유리/오크)
    meta/DailyProgress.kt                   일일 도전 연속 클리어·보상 규칙 (순수 Kotlin, DailyProgressTest)
    meta/Boosters.kt                        부스터 표시 정보·물방울 충전 비용(10)·재고 상한(9)
    meta/Achievements.kt                    Phase 4 업적 12종 정의·진행도 판정·보상 합계 (순수 Kotlin, AchievementsTest)
    audio/BgmPlayer.kt                      MediaPlayer 무한 루프 BGM 4곡 (GREENHOUSE 메뉴·햇살·도감 / AUTUMN 가을 / MOONLIT 달빛·겨울 / PUZZLE 퍼즐, ducking, 볼륨 배율, 백그라운드 정지)
    audio/BgmTrackState.kt                  BGM 트랙 전환 상태 기계(요청 트랙과 실제 올라간 트랙 분리 — v0.8.0-guide 전환 버그 수정, 순수 Kotlin)
    meta/TutorialGuide.kt                   게임 설명 자동 노출 규칙(스테이지 1 첫 진입 · `tutorial_seen`)
    audio/SfxPlayer.kt / Haptics.kt         SoundPool SFX 24종(차임·업적·이어하기 포함) · Vibrator/VibratorManager 햅틱 3종
    game/Timeline.kt                        MoveResult(events) → 연출 큐(MoveTimeline), v2.9 타이밍 밴드 + 가위/새로고침 큐
    game/GameSession.kt                     GameEngine 연결, withFrameNanos 프레임 루프, 입력 처리, 가위 확인 바·일일 보상·이어하기·업적
    game/Fx.kt                              파편·파문·충격파 링·봉인 균열·태양꽃·프리즘·가위·새로고침 연출 모델, StageResult, 폭발 파티클(v10: 다면 파편·프리즘 별가루 강화 · v12 `FlashFx.order`)
    game/ComboFx.kt                         **v12 신규** — 연쇄 콤보 순수 모델: 화면 미세 흔들림(`ScreenShakeFx`·`screenShakeFor`/`screenShakeOffset`), 플로팅 콤보(`FloatingComboFx`·`comboTextFor`·`floatingComboVisual`), 연쇄 황금/무지개 스파크(`spawnChainSunSparks`, kind 4·5)
    ui/BoardArt.kt                          육각 기하, 유리 보드 프레임(v11 곡면 반사 광택·네 모서리 보태니컬 잎사귀/덩굴 장식), 보석(베벨·스페큘러·층 + v11 45도 스페큘러 아크·내포물/카우스틱·하단 림라이트), 프리즘·봉인·태양꽃 그래픽
    ui/BoardCanvas.kt                       30칸 보드 단일 Canvas (v2.2·v2.6·v2.9 + 특수 타일/드래그 호버 + 가위 대상/연출 + v10 빈 칸 발광 정리·Plus 폭발 플레어·프리즘 스펙트럼 링 · v12 황금 햇살/무지개 프리즘 스파크 kind 4·5)
    ui/ComboOverlay.kt                      **v12 신규** — `ComboEdgeFlash`(화면 가장자리 햇살/프리즘 글로우 플래시) · `FloatingComboOverlay`(`2연쇄! ✨` 금빛/민트 · `3연쇄! 🌈` 무지개 글자 · `대폭발! xN 💎` 다이아몬드)
    ui/PuzzleBackdrop.kt                    v11 퍼즐 화면 챕터별 온실 배경 레이어 — `PuzzleChapter`(햇살/가을/달빛/겨울) 매핑·딥 틴트(0.64~0.68)·God rays·부유 빛가루, 일일 도전 날짜 순환
    ui/TrayCanvas.kt                        하단 3슬롯 트레이 Canvas (탭 선택 + 드래그 시작 + 새로고침 빛 쓸기 + v11 오목한 유리 받침 홈 `drawTraySocket`)
    ui/DragState.kt                         트레이→보드 드래그 고스트·호버 상태
    ui/GameScreen.kt / ResultOverlay.kt     **v13**: 퍼즐 화면 상시 힌트 블록 제거·목표 `💥 0/2`·`🌈 0/2` 아이콘 배지·부스터 `✂️ n`/`🔄 n` 숫자 배지·태양꽃/프리즘 문구 축소, 클리어 팝업 `STAGE CLEAR!`+별 3개+`clear_dome.webp`+보상 배지 2~3개+`다음 스테이지`·`다시`·`목록`·`온실` 버튼(영수증 내역·긴 문장 제거), 실패 팝업 간소화 (v12 연쇄 연출·크림 톤 유지)
    ui/HubModel.kt                          **v13 신규** — 순수 Kotlin 허브 모델(`HubChapter` 햇살·가을·달빛·겨울, 돔 리소스·챕터 별 합계·순환 이동) + 미니멀 배지 문구(`goalBadgeEmoji`/`goalBadgeText`, `boosterBadgeText`/`boosterIsDim`, `RewardBadge`/`clearRewardBadges`, `chapterClearBadge`)
    ui/StageSelectScreen.kt                 **v13 전면 재작성** — `v2.2` 메인 온실 허브: 상단 HUD(`💧 25`·`⭐ 12/90` + `?` `🔊` `⚙` `🏆` 아이콘 버튼)·`GLASS TERRA` 세리프 로고·중앙 유리 돔 테라리움(좌우 화살표로 4챕터 전환, 잠긴 챕터 `🔒`)·큰 `PLAY · STAGE N` 버튼·`📅 일일 도전`/`🗺 스테이지` 원형 버튼 + 스테이지 1~30 크림 유리 시트(부스터 충전 칩·아이콘 목표 배지 카드·모두 열기)
    ui/HomeScreen.kt                        하단 탭(퍼즐·온실·도감) · v12 반투명 크림 유리 내비게이션 바 + 황동 레일
    ui/GreenhouseScreen.kt                 **v13**: 상단 `💧 25`·`🌱 1`·`✨ 0/4` 아이콘 배지, 헤더 영문 부제·사운드 토글 제거(`?` `⚙`), 무대 위 복원 패널·잠긴 온실 긴 안내 카드·식물 3종 선택 칩 줄 제거(중복 정리), 상세 패널 문장 축소 + 온실 4곳 전환·탭 반짝임·God rays·오크 선반·물 주기·해금·복원·장식 레이어·"꾸미기" + v12 무대 380~640dp·물 주기 이펙트·성장 토스트·크림 톤
    ui/GreenhouseFx.kt                      **v12 신규** — 온실 무대 높이(`greenhouseStageHeightDp`)·화분 높이·성장 토스트 문구(`growToastText`)·물 주기 1줄 부제(`wateringSubText`)·물 주기 이펙트(`drawWateringFx`: 물방울 낙하 + 금빛 성장 반짝임)
    ui/GreenhouseDeco.kt                   v2.10/v10 온실 꾸미기 — 장식 4종(벤치·분수·랜턴·아치) `deco_{slot}.webp` 일러스트 에셋 + 기본/유리/오크 색조·광택 틴트·슬롯 연출, 스냅 슬롯 마커·반짝임, 밝은 유리 꾸미기 시트(GreenhouseDecoSheet)
    ui/PlantArt.kt                         식물 12종 4단계 렌더링 — 0~1단계 Canvas 씨앗·새싹, 2~3단계 보태니컬 일러스트 에셋 + 오라·반짝임·개화 연출 (온실·도감 공용)
    ui/GlassStyle.kt                       v2.2 유리+오크 공통 스타일(`glassPanel`/`glassChip`), God rays, 오크 선반 드로잉 · v12 `creamPanel`/`creamChip`(v2.10 크림 유리 + 금빛 테두리)
    ui/CodexScreen.kt                       식물 도감 (온실별 묶음 3+3+3+3, 총 12종) · **v13**: 헤더 부제·사운드 토글 제거(`?` `⚙`), `🔍 3/12`·`🌺 1/12` 아이콘 배지 + 진행 바, 중복 문장 제거·설명 3줄 말줄임
    ui/SettingsSheet.kt                     Phase 4 설정 시트 (배경음악·효과음 켜기/끄기 + 볼륨 슬라이더, 햅틱) · v12 크림 톤
    ui/AchievementsSheet.kt                 Phase 4 업적 시트(12종 진행도·보상) + 업적 토스트 · v12 크림 톤
    ui/HowToPlaySheet.kt                    v0.8.0-guide 인게임 게임 설명 시트(밝은 유리 카드형 — 기본 배치·10개 폭발, 연쇄 폭발 팁, 특수 타일 & 부스터)
    ui/Buttons.kt / Theme.kt / Labels.kt    유리 버튼·아이콘·테마·목표 문구 · v12 `Sunlit` 팔레트·크림/에메랄드 버튼·`GlassIconButton(light)` · **v13** `IconKind` 에 `ARROW_RIGHT`·`CLOSE`·`CALENDAR`·`GRID`·`LEAF` 추가, `GlassIconButton(circle)` 원형 버튼, `IconBadge(glyph, text, light, done)` 아이콘+숫자 배지
  src/main/res/raw/*.ogg                    유리 ASMR 효과음 키트 SFX 24개 + BGM 루프 4곡 (bgm_greenhouse·bgm_autumn·bgm_moon·bgm_puzzle, tools/render_kit_sfx.py · generate_bgm.py)
  src/main/res/drawable-nodpi/greenhouse_bg.webp         햇살 온실 배경 (AI 생성, tools/art/greenhouse_bg_raw.png)
  src/main/res/drawable-nodpi/autumn_greenhouse_bg.webp  가을 온실 배경 (AI 생성, tools/art/autumn_greenhouse_bg_raw.png, 인물 없음)
  src/main/res/drawable-nodpi/moon_greenhouse_bg.webp    달빛 온실 배경 (AI 생성, tools/art/moon_greenhouse_bg_raw.png)
  src/main/res/drawable-nodpi/winter_greenhouse_bg.webp  겨울 온실 배경 (AI 생성, tools/art/winter_greenhouse_bg_raw.png, 인물 없음)
  src/main/res/drawable-nodpi/plant_{id}.webp             식물 12종 보태니컬 일러스트 (AI 생성, 흰 배경 제거·알파, tools/plant_cutout.py, 인물 없음)
  src/main/res/drawable-nodpi/deco_{slot}.webp            장식 4종(벤치·분수·랜턴·아치) 보태니컬 일러스트 (AI 생성, 흰 배경 제거·알파, tools/deco_cutout.py, 인물 없음)
  src/main/res/drawable-nodpi/lobby_conservatory_bg.webp **v13** 햇살 유리 온실 로비 풀 일러스트 배경 756×1344 (AI 생성, tools/art/lobby_conservatory_bg_raw.png, 인물 없음)
  src/main/res/drawable-nodpi/dome_{sunlit,autumn,moonlit,winter}.webp  **v13** 챕터별 유리 돔 테라리움 4종 720×960 RGBA 컷아웃 (AI 생성, tools/dome_cutout.py)
  src/main/res/drawable-nodpi/clear_dome.webp             **v13** 클리어 팝업용 빛나는 유리 돔 꽃 일러스트 720×720 RGBA 컷아웃 (AI 생성, tools/dome_cutout.py)
  src/test/java/.../MoveTimelineTest.kt     연출 타이밍·큐 재생 일치·부스터 큐 JUnit 12개
  src/test/java/.../game/ExplosionFxTest.kt v10 폭발 파티클(일반 26·연쇄 34·연쇄3+ 프리즘 별가루 42) JUnit 3개
  src/test/java/.../meta/GardenTest.kt      온실 4곳·식물 12종 성장 비용·복원 단계·해금 체인·장식 스냅 슬롯 JUnit 11개
  src/test/java/.../meta/DailyProgressTest.kt 일일 연속 클리어·보상·부스터 상수 JUnit 6개
  src/test/java/.../meta/AchievementsTest.kt  업적 12종 판정·보상 JUnit 5개
  src/test/java/.../audio/BgmPlayerTest.kt     BGM 트랙 전환(GREENHOUSE→PUZZLE→AUTUMN→MOONLIT)·유지·백그라운드·음소거 JUnit 8개
  src/test/java/.../meta/TutorialGuideTest.kt   게임 설명 자동 노출 규칙 JUnit 5개
  src/test/java/.../ui/PuzzleChapterTest.kt    v11 퍼즐 배경 챕터 매핑 — 스테이지 경계·카탈로그 분포·일일 날짜 순환·틴트 알파 JUnit 5개
  src/test/java/.../game/ComboFxTest.kt        v12 연쇄 콤보 — 화면 흔들림 범위/감쇠·플로팅 콤보 문구/보간·연쇄 황금/무지개 스파크 JUnit 20개
  src/test/java/.../ui/GreenhouseFxTest.kt     v12 온실 무대 높이(≥55%)·화분 높이·성장 토스트·컴팩트 부제·물 주기 이펙트 JUnit 10개
  src/test/java/.../ui/SunlitPaletteTest.kt    v12 v2.10 크림·금빛 팔레트 명도·WCAG 대비·다크 퍼즐 팔레트 유지 JUnit 6개
  src/test/java/.../ui/DailyHeaderTest.kt      v12 일일 도전 헤더 제목(`일일 도전`)·네 템플릿 부제 2줄 수용 JUnit 3개
  src/test/java/.../ui/MinimalUiTest.kt        **v13** 허브 챕터 4종·돔 리소스·목표/부스터/보상 배지 문구 JUnit 12개
tools/render_kit_sfx.py                     유리 ASMR 효과음 키트 HTML 의 Web Audio 합성 엔진을 헤드리스 Chromium OfflineAudioContext 로 렌더링 → SFX 24종 OGG (kit 에 없는 슬롯은 키트 음색으로 파생)
tools/generate_sfx.py                       (이전) numpy 합성 + 스테레오 리버브 SFX 생성 스크립트 — 현재 raw SFX 는 render_kit_sfx.py 결과물
tools/generate_bgm.py                       tools/bgm_src/* 4곡(petals_under_glass·terracotta_afternoon·glasshouse_moon·puzzle_bgm_01) → -21 dBFS 무한 루프 OGG 4곡 (eq-power 크로스페이드)
tools/plant_cutout.py                       tools/art/plant_{id}_raw.png(흰 배경) → 외곽선 정리·알파 투명화 → 600×800 WebP (Pillow+OpenCV)
tools/deco_cutout.py                        tools/art/deco_{slot}_raw.png(흰 배경) → 외곽선 정리·알파 투명화 → 슬롯 비율 WebP (장식 4종, 랜턴·분수는 갇힌 순백 구멍도 제거)
tools/dome_cutout.py                        **v13** tools/art/dome_{sunlit,autumn,moonlit,winter}_raw.png · clear_dome_raw.png(흰 배경) → 알파 컷아웃 → 720×960 / 720×720 WebP (clear_dome 은 빛무리 전역 제거·윤곽 매끄럽기)
tools/bgm_src/* · tools/art/*.png           BGM 원본 4곡(사용자 제공) · 온실 배경·식물·장식·유리 돔 원본 이미지
docs/glass-terra-rules-v1.md               규칙 v1(1~17장) + Phase 2(18~22장) + Phase 3(23~27장) + Phase 4(28~32장) + Phase 5(33~36장) + Phase 6(37장) + Phase 7(38장) + v0.8.0-guide(39장) + v0.8.1-ui(40장) + v0.9.0-visual(41장) + v0.9.5-art(42장) + v1.0.0-rc1(43장) + v1.0.0-rc2(44장)
docs/ci-build.yml                          `.github/workflows/build.yml` 로 복사해 쓰는 CI 워크플로 예시
```

## 실행

JDK 17과 Android SDK(플랫폼 android-36, build-tools 35.0.0)가 필요하다
(`JAVA_HOME`, `ANDROID_HOME` 또는 루트 `local.properties` 의 `sdk.dir`).

```bash
# 단위 테스트 + 1,000판 시뮬레이션 테스트 (core 102개)
./gradlew :core:test

# 1,000판 시뮬레이션 표만 따로 보기 (스테이지 1~30 × 1,000판 = 30,000판)
./gradlew :core:simulate
./gradlew :core:simulate -Pgames="500 2026 16"

# v1.0.0-rc2: 코어 테스트 + 앱 테스트(106개) + 디버그 APK 빌드
./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug -Duser.home=$HOME
# → app/build/outputs/apk/debug/app-debug.apk  (1.0.0-rc2)

# 유리 돔 테라리움 일러스트 다시 만들기 (tools/art/dome_*_raw.png · clear_dome_raw.png → dome_*.webp · clear_dome.webp)
python3 tools/dome_cutout.py

# 식물 일러스트 다시 만들기 (tools/art/plant_{id}_raw.png → plant_{id}.webp)
python3 tools/plant_cutout.py

# 온실 장식 일러스트 다시 만들기 (tools/art/deco_{slot}_raw.png → deco_{slot}.webp)
python3 tools/deco_cutout.py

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
  - 하단 탭이 **"온실"** 로 바뀌고, 화면 상단에서 온실을 오간다. 달빛 온실은 햇살 온실 복원 4단계(완전 복원)를 마치면 열린다(테스트용 "모든 스테이지 열기" 로도 열림). **Phase 5에서 가을 온실이 사이에 추가되어 해금 순서·복원 포인트는 햇살 → 가을 → 달빛 → 겨울 기준으로 바뀌었다(아래 Phase 5 참고).**
  - 달빛 온실 전용 배경 `moon_greenhouse_bg.webp`(AI 생성, 인물 없음) + 식물 3종 Canvas 벡터 아트:
    **달빛 이끼**(일반, 열리면 바로) · **별빛 난초**(희귀, 씨앗 1개) · **수정 양치**(에픽, 씨앗 1개) — 모두 4단계 성장.
  - 스테이지 16~20 클리어로 달빛 온실 복원 포인트가 쌓이고(첫 클리어 2·재클리어 1, 8점마다 1단계, 최대 4단계), 단계마다 물방울 +10.

## Phase 4 앱

- **겨울 온실 + 식물 9종 도감 완성 (v2.3 테마: 눈과 얼음, 크리스털 장식)** (Phase 5에서 가을 온실이 사이에 추가되어 온실 순서·해금 체인은 아래 Phase 5 참고)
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
  - 첫 폭발 · 첫 연쇄 · 3연쇄 · 첫 개화 · 도감의 절반(Phase 5 기준 6종 발견) · 식물 도감 완성(Phase 5 기준 12종 개화, 씨앗 +1) · 온실 첫 복원 · 온실 한 곳 완전 복원 ·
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

## Phase 5 앱

- **4온실 순서 (v2.3): 햇살 → 가을 → 달빛 → 겨울**
  - `Garden.GREENHOUSES` 순서와 해금 체인이 **햇살(처음부터) → 가을(햇살 복원 4단계) → 달빛(가을 복원 4단계) → 겨울(달빛 복원 4단계)** 로 바뀌었다.
    온실 화면 상단 칩은 4개(햇살·가을·달빛·겨울 온실 · 열림/잠김), 테스트용 **"모든 스테이지·온실 열기"** 는 4개 온실을 모두 연다.
  - 스테이지별 복원 포인트 매핑: **1~10 햇살**, **11~15 가을**(`autumn_restore_points`), **16~20 달빛**(`moon_restore_points`), **21~30 겨울**(`winter_restore_points`).
    단계 포인트는 챕터 길이에 맞춰 **10스테이지 챕터(햇살·겨울) 8점/단계**, **5스테이지 챕터(가을·달빛) 4점/단계** — 11~15 첫 클리어(10점)와 재클리어 6점이면 4단계에 닿는다(기존 달빛도 같은 기준으로 맞췄다).
  - 달빛 온실 저장 키는 기존 진행도를 잃지 않도록 `moon_restore_points` 를 그대로 쓴다(`moonlit_restore_points` 로 바꾸지 않음).
  - 챕터 클리어 안내(결과 팝업)도 10 → "햇살 복원 후 가을 온실", 15 → "가을 복원 후 달빛 온실" 로 맞췄다.
- **가을 온실 + 식물 3종 추가 (총 12종, 도감 완성)**
  - 가을 온실 배경 `autumn_greenhouse_bg.webp`(AI 생성 756×1344, 단풍·호박·호박등·따뜻한 햇살, **인물·미소녀 없음**) + 식물 3종 Canvas 벡터 아트:
    **단풍 분재**(`maplebonsai`, 일반, 열리면 바로) · **호박등 꽃**(`pumpkinlantern`, 희귀, 씨앗 1개) · **황금 국화**(`goldchrys`, 에픽, 씨앗 1개) — 모두 4단계 성장(10/20/30 물방울).
  - 도감은 **햇살 3 · 가을 3 · 달빛 3 · 겨울 3 = 총 12종**(발견/개화 n/12, 온실별 n/3).
  - 업적 기준 갱신: **"도감의 절반" = 식물 6종 발견**, **"식물 도감 완성" = 식물 12종 개화**(씨앗 +1). `AchievementState` 에 `autumnStep` 추가로 가을 온실 복원도 업적·완전 복원 수에 포함된다.
- 버전: `versionCode 5`, `versionName 0.5.0-p4`. BGM·SFX 구조는 현행 유지.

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

자세한 Phase 2·3·4·5 규칙·수치·밸런스 판단은 [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md) 18~36장을 본다.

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
- **업적(Phase 4)**: 12종, 달성 시 물방울·씨앗 보상을 1회만 지급(Phase 5: 도감의 절반 6종 발견 · 도감 완성 12종 개화).
- **온실 4곳(Phase 5)**: 햇살 → 가을 → 달빛 → 겨울 순서, 앞 온실 복원 4단계로 다음 온실 해금. 복원 포인트 1~10 햇살 · 11~15 가을 · 16~20 달빛 · 21~30 겨울, 10스테이지 챕터 8점/단계 · 5스테이지 챕터 4점/단계.
- **물방울·씨앗**: 클리어 10 + 최초 클리어 10 + 별 3개 5 · 씨앗: 마일스톤(5·10·15·20·30) 최초 클리어 각 1 + 업적 보상

자세한 내용과 스테이지 1~30 최종 수치는 [`docs/glass-terra-rules-v1.md`](docs/glass-terra-rules-v1.md) 를 본다.

## 메모

- `core` 는 Android 의존성이 전혀 없어 그대로 JVM 테스트·CLI 시뮬레이터·서버 도구·Android 앱(`app`)에서 돌아간다.
- `.github/workflows/` 는 아직 저장소에 없다. CI 에서 APK 를 받으려면 [`docs/ci-build.yml`](docs/ci-build.yml) 내용을
  `.github/workflows/build.yml` 로 추가하면 된다(JDK 17 + Android SDK 내장 러너에서 `:core:test :app:testDebugUnitTest :app:assembleDebug`,
  산출물 `app-debug.apk` 업로드).
- 메모리가 작은 컨테이너에서 `user.home` 이 비어 있으면 debug keystore 경로를 못 찾으니 `./gradlew ... -Duser.home=$HOME` 로 실행한다.

## Phase 6 앱 — v2.2 비주얼 퀄리티 업그레이드

- **식물 12종 보태니컬 일러스트**: `images` 로 그린 고퀄리티 화분 일러스트를 `tools/plant_cutout.py` 로 흰 배경 제거·알파 투명화해 `plant_{id}.webp`(600×800)로 저장. 씨앗·새싹(0~1단계)은 Canvas, 봉오리(2단계)는 차분하게 낮춘 일러스트, 개화(3단계)는 꽃 에셋 + 오라·별가루·빛가루·개화 빛 고리로 피어난다. **인물·미소녀 없음.**
- **유리 + 오크 UI**: `GlassStyle.kt` 의 `glassPanel`(반투명 유리 그라디언트 + 사선 광택 + 얇은 흰색 하이라이트 테두리 + 깊이 그림자, `oakRim` 으로 따뜻한 오크 나무 테두리)을 보드 프레임·트레이·상단 HUD·결과/설정/업적 팝업·스테이지/도감 카드·하단 내비게이션·온실 패널에 적용.
- **보드·타일**: 오크 테두리·황동 리벳·유리 판 보드 프레임, 보석 타일의 두께·굴절 반사·상단 스페큘러·프리즘 스윕 림, 연쇄 폭발 시 무지갯빛 프리즘 광선·스펙트럼 고리·4각 섬광.
- **온실**: 유리 돔 God rays · 오크 나무 선반 · 오크 프레임.
- **스테이지 11~15 제목**: 가을 온실 테마로 정리(11 첫 단풍과 프리즘 · 12 호박빛 태양꽃 · 13 단풍 숲의 봉인 유리 · 14 수확의 시험 · 15 가을 온실 완성). 규칙·수치·시뮬레이션 결과는 그대로.
- **빌드**: `versionCode 6`, `versionName "0.6.0-polish"` — `downloads/glass-terra-v6-polish-debug.apk`.

## Phase 7 앱 — v2.10 별 밸런스 · BGM 4곡 · 온실 꾸미기

- **별 2·3개 점수 기준 현실화** (`stages.json` + `DailyChallenge.kt`): 시뮬레이터 클리어 점수 분포 기준
  `star2Score ≈ P25~P35`(클리어 중 2★ 이상 65~85%) · `star3Score ≈ P65~P75`(3★ 20~45%).
  **모든 30개 스테이지에서 2★ 이상 ≥ 65% · 3★ ≥ 20% · 3★ 0% 스테이지 없음**. 클리어 점수가 하나뿐인
  13·16·18·21·23·26번은 `star2Score = star3Score` 로 두어 클리어 = 3★ 로 현실화했다. 일일 도전 템플릿 4종도 같은 기준
  (온실지기의 도구 1620/1660 · 연쇄의 노래 1420/1440 · 봉인의 아침 900/920 · 프리즘 정원 820/860). 전체 표는 규칙 문서 §38.1.
- **BGM 4곡 (v2.10 §7)**: `tools/generate_bgm.py` 가 원본 4곡을 곡 끝 페이드아웃을 잘라 내고 앞부분과 eq-power 크로스페이드한
  무한 루프 OGG(RMS **-21.0 dBFS**, 피크 ≤ -1 dBFS)로 만든다.
  - `bgm_greenhouse.ogg` (petals_under_glass, 169초) → 메뉴·스테이지 선택·햇살 온실·도감
  - `bgm_autumn.ogg` (terracotta_afternoon, 167.5초) → 가을 온실
  - `bgm_moon.ogg` (glasshouse_moon, 168.5초) → 달빛·겨울 온실
  - `bgm_puzzle.ogg` (Glass_Terra_Puzzle_BGM_01, 38.5초) → 퍼즐 플레이(스테이지·일일 도전)
  - `BgmTrack` 4종 + 화면별 자동 전환. 기존 ducking · BGM 토글 · 설정 볼륨 슬라이더 · 백그라운드 정지를 그대로 적용.
- **온실 꾸미기 — 장식 스냅 슬롯 4곳 (v2.10 5장)**: 온실 장면의 고정 위치에 **벤치·쉼터(복원 1단계) · 분수·수조(2단계) · 랜턴·조명(3단계) · 아치·정원 장식(4단계)**
  슬롯이 하나씩 해금된다. 온실 우상단 **"꾸미기 n/4"** 버튼 → 밝은 유리·정원 감성의 꾸미기 시트에서 슬롯별 켜기/끄기와
  **기본/유리/오크** 3스타일을 고르면 장면과 로컬(`deco_{온실}_{슬롯}_on`·`_style`)에 즉시 저장된다.
  장식은 Canvas 벡터 아트(인물·미소녀 없음)이며 퍼즐 밸런스·점수에 영향을 주지 않는다.
- **설정**: BGM·SFX 개별 볼륨 슬라이더(0~100%, 5% 단위)와 켜기/끄기(음소거)가 함께 동작하고 값이 기기에 저장된다(기존 구현 유지·점검).
  기존 유리 ASMR 효과음 키트 SFX 24종은 그대로 유지했다.
- **빌드**: `versionCode 7`, `versionName "0.7.0-v210"` — `downloads/glass-terra-v7-debug.apk`.

## v0.8.0-guide — BGM 전환 버그 수정 · 인게임 게임 설명

실기기 테스트에서 발견된 두 가지를 고치고 더한 버전이다(규칙·스테이지·점수 밸런스는 그대로).

- **BGM 트랙 전환 버그 수정** (`audio/BgmPlayer.kt` + `audio/BgmTrackState.kt`)
  - 원인: `play(track)` 이 `current = track` 을 먼저 넣고 `startTrack()` 안에서 `current == track && ...` 로 비교해서,
    첫 곡이 재생 중이면 다른 곡을 요청해도 "이미 같은 곡"으로 오인해 **절대 바뀌지 않았다**.
  - 수정: **요청된 곡(`requested`) 과 실제로 플레이어에 올라간 곡(`loaded`)** 을 분리한 순수 Kotlin 상태 기계 `BgmTrackState` 를 두고,
    `play()` 는 직전 요청과 비교해 유지(true→false)/교체(true→새 플레이어)를 판단한다. 다른 곡이면 기존 MediaPlayer 를 내리고 새 곡을 시작한다.
    준비 중(`prepareAsync`) 교체·같은 곡 유지·BGM 껐다 켜기·백그라운드 복귀(그 사이 곡이 바뀌었으면 교체)도 같은 상태 기계로 처리한다.
  - 테스트: `app/src/test/.../audio/BgmPlayerTest.kt` JUnit 8개 — `GREENHOUSE → PUZZLE → AUTUMN → MOONLIT` 전환마다 실제로 교체되는지,
    같은 곡 재요청 유지, 준비 중 교체, 음소거 후 재개, 백그라운드 복귀, release 후 재시작 검증.
- **인게임 게임 설명 / 튜토리얼** (`ui/HowToPlaySheet.kt` · `meta/TutorialGuide.kt` · `ProgressStore.kt`)
  - 스테이지 선택 상단(능력치 줄 오른쪽)·플레이 HUD 줄·온실·도감 헤더의 **`?` 유리 버튼**으로 언제든 여는 **밝은 유리 카드형 시트**.
  - 카드 3장: ① 기본 배치 & 10개 폭발 ② 도미노 연쇄 폭발 팁(주변 6칸 +1 · 9개 옆에서 촉발 → 고득점·별 3개의 핵심) ③ 특수 타일 & 부스터(프리즘·태양꽃·봉인 유리·가지치기 가위·트레이 새로고침).
  - 첫 실행에서 **스테이지 1에 처음 들어갈 때 한 번 자동**으로 뜨고(`tutorial_seen` 미기록 시), "알겠어요!" 버튼·✕·백 버튼으로 닫힌다. 닫은 뒤에는 다시 자동으로 뜨지 않는다.
  - 테스트: `app/src/test/.../meta/TutorialGuideTest.kt` JUnit 5개.
- **빌드**: `versionCode 8`, `versionName "0.8.0-guide"` — `downloads/glass-terra-v8-debug.apk`.
- 상세 설계·모듈 표는 `docs/glass-terra-rules-v1.md` §39.

## v0.8.1-ui — 실기기 녹화 영상 UI 겹침·잘림 수정

Galaxy S21 녹화 영상(`v0.8.0-guide`)에서 확인된 4가지를 고쳤다(규칙·밸런스 변경 없음).

- **스테이지 선택**: `GlassButton` 을 높이 고정(`height`)에서 최소 높이(`heightIn(min)`)로 바꿔 이어하기 버튼 부제 넘침 해결(`subMaxLines`·부제 10.5sp 말줄임).
  상단 부제 `"빛과 생명을 모으는 온실 퍼즐"` 한 줄(10.5sp) · 부스터 충전 칩은 물방울 아이콘(`DropletGlyph`)+`+10` 표기(접근성 설명 포함) · 설정/전체 열기 버튼과 버전 문구를 분리 배치.
- **온실**: 장면 박스 170dp → **300dp** + 화면 전체 세로 스크롤. 잘리던 복원 단계 이름을 장면 안 복원 패널(왼쪽 위)로 옮겨 한 줄로 표시. 배경 `BiasAlignment(0.5, 0.42)`.
- **플레이 힌트**: 10.5sp·`minLines = 2`·`maxLines = 2`·`heightIn(min = 30.dp)`.
- **빌드**: `versionCode 9`, `versionName "0.8.1-ui"` — `downloads/glass-terra-v9-ui-debug.apk`.

## v0.9.0-visual — v10 대형 비주얼·이펙트 업그레이드

`v2.2`·`v2.10` 아트 콘셉트에 맞춘 대형 비주얼·손맛 업그레이드(규칙·스테이지·점수 밸런스는 그대로).

- **타일 선택 시 빈 칸 발광 정리** (`ui/BoardCanvas.kt` · `ui/GameScreen.kt`): 놓을 수 있는 빈 칸 25곳 전부의 링·채움·셀 펄스를 없앴다. 같은 색 타일이 놓인 유효 칸만 밝은 링+`+1` 로 안내하고(다른 색 칸은 어두운 가림), 빈 칸은 기본 보드 상태를 유지한다. **드래그 중 손가락이 올라간 칸(hover target)만** `BlendMode.Plus` 빛무리+이중 링+미리보기로 환하게 빛난다. 프리즘도 타일이 놓인 칸에만 무지갯빛 링. 힌트 문구도 `같은 색 칸 n곳에 놓기 (빈 칸은 끌어다 놓기)` 로 맞췄다.
- **온실 장식 4종 일러스트 에셋화** (`ui/GreenhouseDeco.kt` · `res/drawable-nodpi/deco_{slot}.webp` · `tools/deco_cutout.py`): Canvas 도형 장식(벤치·분수·랜턴·아치)을 `images` 일러스트 + 투명 알파 컷아웃 WebP 로 교체(인물·미소녀 없음). 기존 `plant_cutout.py` 방식에 슬롯 비율 캔버스·랜턴/분수 갇힌 순백 제거를 더했다. `rememberDecoBitmaps()` 로 화면당 1회 디코딩하고 `drawImage` 로 비율 유지 배치. 기본(파스텔)·유리(청록 틴트+사선 광택)·오크(황금 틴트+림 글로우) 3스타일을 색조 필터와 빛 연출로 차별화했고, 분수 물방울·랜턴 가산광·아치 꽃잎·벤치 반짝임도 붙였다. 꾸미기 시트 미리보기도 같은 에셋.
- **복원 단계별 온실 전/후 시각 변화** (`ui/GreenhouseScreen.kt`): 0·1단계는 채도 0.50·밝기 0.84·안개 0.40 인 차분한 초기 유리 온실, 2→3→4단계로 올라갈수록 채도 1.10·밝기 1.02·안개 0.06·God rays 0.40→1.20(+사선 4줄)·따뜻한 햇살(`BlendMode.Screen`) 0.05→0.31·꽃잎 7→22장·반딧불 16→40개·4단계 무지갯빛 굴절 아크가 살아난다.
- **크리스탈 폭발 이펙트 강화** (`ui/BoardCanvas.kt` · `game/Fx.kt`): `BlendMode.Plus` 가산광 빛 플레어·십자 렌즈 플레어·4각 섬광·2중 빛 고리, 연쇄 시 서로 반대로 회전하는 무지갯빛 프리즘 스펙트럼 링 2겹+부챗살 광선. 파편은 밝은 면·어두운 굴절면·반짝이는 모서리가 있는 다면 유리 결정으로 그리고, 개수를 일반 26개(14+12)·연쇄 34개(18+16)·연쇄 3 이상 프리즘 별가루 8개 추가(42개)로 강화했다. `ExplosionFxTest` JUnit 3개 추가.
- **빌드**: `versionCode 10`, `versionName "0.9.0-visual"` — `downloads/glass-terra-v10-debug.apk`. `:core:test` 102개 · `:app:testDebugUnitTest` 50개 통과.
- 상세 설계·모듈 표는 `docs/glass-terra-rules-v1.md` §41.

## v0.9.5-art — v11 퍼즐 화면 아트·보석 타일 업그레이드

`v10` 실기기에서 "퍼즐은 크게 달라진 걸 모르겠다"고 느낀 지점(배경·보드·타일이 여전히 단색 청록 Canvas 위주)을 `v2.2`·`v2.10` 아트 방향으로 끌어올렸다(규칙·스테이지·점수 밸런스는 그대로, 새 이미지 에셋 없음).

- **챕터별 온실 배경 레이어** (`ui/PuzzleBackdrop.kt` · `GlassTerraApp.kt`): 퍼즐 화면 뒤에 스테이지 챕터의 기존 온실 배경 WebP(1~10 햇살 · 11~15 가을 · 16~20 달빛 · 21~30 겨울)를 깔고, 어두운 에메랄드/딥 틴트 오버레이(alpha 0.64~0.68, 0.62~0.72 범위) + 부드러운 God rays + 부유 빛가루 26개 + 가장자리 비네트를 얹었다. 일일 도전은 날짜별로 4온실 분위기를 순환한다. `PuzzleChapter` 매핑은 `PuzzleChapterTest` JUnit 5개로 검증.
- **보드 프레임·보석 타일 한 단계 업그레이드** (`ui/BoardArt.kt`): 보드 프레임에 유리 판 곡면 스펙큘러 아크 2겹과 오크 테두리 하이라이트, 네 모서리 보태니컬 잎사귀·덩굴 장식(프레임 가장자리 잎 2장 + 안쪽 덩굴 줄기와 잎 3장 + 덩굴손 + 금빛 열매, 금빛 잎맥)을 더했다. `drawGem` 은 안쪽 깊은 보석 내포물·카우스틱 물결, 상단 45도 곡면 스페큘러 아크, 하단 반사 림라이트를 보강해 더 입체적인 투명 유리 보석이 됐다(숫자·색맹 문양 가독성 유지).
- **트레이 오목한 유리 받침 홈** (`ui/TrayCanvas.kt`): 슬롯마다 안쪽 그림자·오목한 유리 바닥 그라디언트·아래 두 변 림라이트·굴절 빛무리·테두리 링을 그려 타일이 쏙 들어앉을 자리를 보여 준다.
- **클리어 팝업 버튼 잘림 수정·온실 안내** (`ui/ResultOverlay.kt` · `ui/Buttons.kt` · `ui/GameScreen.kt`): 실기기에서 `스테이지 ...`로 잘리던 오른쪽 버튼을 14sp·좌우 패딩 10dp·`softWrap = false`·가중치 1.18로 넓혀 말줄임이 생기지 않게 했다. 물방울을 얻으면 `💧 얻은 물방울로 '온실' 탭에서 식물을 키우고 꾸며 보세요` 안내 칩과 `온실 가기` 보조 버튼(챕터 온실 선택 후 온실 탭 이동)을 보여 준다. 기존 3버튼 레이아웃은 유지.
- **빌드**: `versionCode 11`, `versionName "0.9.5-art"` — `downloads/glass-terra-v11-debug.apk`. `:core:test` 102개 · `:app:testDebugUnitTest` 55개 통과.
- 상세 설계·모듈 표는 `docs/glass-terra-rules-v1.md` §42.

## v1.0.0-rc1 — v12 대형 아트·콤보·온실 리뉴얼

`v11` 실기기 영상 피드백을 묶어 "확 달라진 느낌이 오는 대형 덩어리"로 구현했다(규칙·스테이지·점수 밸런스 `core/` 와 저장 키는 그대로).

- **연쇄 콤보 풀 이펙트 + 타격감** (`game/ComboFx.kt` · `ui/ComboOverlay.kt` · `ui/BoardCanvas.kt` · `game/GameSession.kt`)
  - **화면 미세 흔들림**: 일반 폭발 1.6dp·120ms(쫀득한 감쇠 진동), 2연쇄 3.4dp · 3연쇄 4.2dp · 4연쇄 이상 5.0dp(상한) · 220ms 스프링 탄성 흔들림.
  - **화면 가장자리 햇살/프리즘 글로우 플래시**: 2연쇄 금빛/민트 가장자리 띠, 3연쇄 이상 무지개 프리즘 테두리+네 모서리 스펙트럼 광채, 4연쇄 이상 모서리 별 섬광 (`BlendMode.Plus`).
  - **플로팅 콤보 텍스트**: 2연쇄 `2연쇄! ✨`(금빛/민트) · 3연쇄 `3연쇄! 🌈`(무지개 글자+회전 프리즘 고리) · 4연쇄 이상 `대폭발! xN 💎`(다이아몬드). 터진 칸 위에서 떠오르며 스케일 팝업 → 페이드 아웃(약 850ms).
  - **연쇄 스파크**: 연쇄가 오를수록 황금 햇살 스파크(kind 4, 9→13개)와 무지개 프리즘 스파크(kind 5, 3연쇄부터 4→10개)가 더해진다(기존 v10 파티클 26/34/42개는 유지).
- **v2.10 화사한 크림·유리·금빛 톤 리뉴얼** (`ui/Theme.kt` · `GlassStyle.kt` · `Background.kt` · `Buttons.kt` · `StageSelectScreen.kt` · `HomeScreen.kt` · `GreenhouseScreen.kt` · `CodexScreen.kt` · `ResultOverlay.kt` · `AchievementsSheet.kt` · `SettingsSheet.kt` · `StarRating.kt`)
  - `Sunlit` 팔레트 신설 — 배경 `#EAF6E6→#8EC7AE` 에메랄드/세이지 그라디언트 + 천창 햇살 아우라·꽃잎·빛가루, 카드 `#FFFCF2→#EBF4EE` 크림/라이트 프로스트 유리 + 금빛/황동 테두리, 글자 짙은 숲녹색 `#143B35`·브론즈(대비 WCAG AA 이상, `SunlitPaletteTest`).
  - 스테이지 선택 상단에 **`GLASS TERRA` 보태니컬 엠블럼 배너**(유리 돔·햇살·잎사귀 메달리온) 추가. 카드·칩·버튼·내비게이션 바·업적/설정/결과/프리즘 팝업 모두 크림 유리 톤. 퍼즐 보드·HUD·트레이는 기존 다크 유리 톤을 유지해 타일 가독성을 지킨다. 상태줄·내비바 아이콘은 홈(밝음)/플레이(어두움)에 맞춰 자동 전환.
- **온실 메인 무대 대폭 확장 + 물 주기 이펙트** (`ui/GreenhouseScreen.kt` · `ui/GreenhouseFx.kt`)
  - 온실 무대를 화면 높이의 56%(최소 380dp, 최대 640dp; 일반 폰 800dp → 448dp)로 확장하고 화분도 무대에 비례해 키웠다. 복원 패널·식물 카드·상세 패널·잠금 안내는 크림 유리 톤.
  - 물 주기 시 물방울 14개 낙하 + 화분 주변 금빛 고리·4각 별 반짝임 18개 + 금빛 가루가 퍼지고, **`새싹으로 자랐어요! 🌱`** (봉오리 `🌿` · 개화 `🌺`) 토스트 배너가 2초간 뜬다.
  - 물방울 부족 부제를 `물방울 부족 25/30 · 퍼즐에서 모으기` 컴팩트 1줄로 정리.
- **실기기 영상 버그 수정**: 일일 도전 헤더 `일일 도전 · 가...` 잘림 수정 — 제목은 짧은 `일일 도전` 한 줄, 긴 템플릿 부제는 9.5sp·최대 2줄 보조 줄로 내려 `...` 가 생기지 않는다(`DailyHeaderTest`).
- **빌드**: `versionCode 12`, `versionName "1.0.0-rc1"` — `downloads/glass-terra-v12-debug.apk`. `:core:test` 102개 · `:app:testDebugUnitTest` 94개(기존 55 + 신규 39) 통과.
- 상세 설계·모듈 표는 `docs/glass-terra-rules-v1.md` §43.

## v1.0.0-rc2 — v13 스토어게임 아트·허브·미니멀 리뉴얼

`v12` 실기기 영상에서 "진짜 스토어 게임이 아니라 정보 화면처럼 보인다"는 피드백을 반영해, **글자를 70% 덜어내고 아트·아이콘이 주인공인 UI**로 재구축했다(규칙·스테이지·점수 밸런스 `core/` 와 저장 키는 그대로, 미소녀 캐릭터·과금 상점 없음).

- **게임 아트 에셋 6종** (`res/drawable-nodpi/` · `tools/dome_cutout.py`): 햇살 유리 온실 로비 풀 일러스트 `lobby_conservatory_bg.webp`(756×1344), 챕터별 유리 돔 테라리움 4종 `dome_sunlit/autumn/moonlit/winter.webp`(720×960 RGBA 컷아웃), 클리어 팝업용 빛나는 유리 돔 꽃 `clear_dome.webp`(720×720 RGBA).
- **첫 화면 = `v2.2` 메인 온실 허브** (`ui/StageSelectScreen.kt` · `ui/HubModel.kt`): 상단 미니멀 HUD(`💧 25` · `⭐ 12/90` + 아이콘 버튼 `?` `🔊` `⚙` `🏆`) → `GLASS TERRA` 로고 → 중앙 유리 돔 테라리움(좌우 화살표로 햇살·가을·달빛·겨울 챕터 전환, 잠긴 챕터 `🔒`) → 큰 에메랄드·금빛 **`PLAY · STAGE N`** 버튼 → 보조 원형 버튼 `📅 일일 도전` · `🗺 스테이지`(1~30 목록 시트). 스테이지 카드는 번호·이름·별 + `💥 2` `🌈 1` 아이콘 목표 배지.
- **퍼즐 화면·클리어 팝업 미니멀** (`ui/GameScreen.kt` · `ui/ResultOverlay.kt`): 보드 위 상시 안내 문장 전부 제거(설명은 `?` 시트에서만), 목표 `💥 0/2` · `🌈 0/2`, 부스터 `✂️ n` · `🔄 n`, 클리어 팝업은 금빛 **`STAGE CLEAR!`** + 별 3개 + `clear_dome.webp` + 보상 배지 `⭐ 640` · `💧 +20`(· `🌱 +1`) 2~3개만 + `다음 스테이지` / `다시` · `목록` · `온실` 버튼. 영수증식 점수 내역·긴 안내 문장 제거.
- **온실·도감 미니멀 정리** (`ui/GreenhouseScreen.kt` · `ui/CodexScreen.kt`): 온실 상단 `💧 25` · `🌱 1` · `✨ 0/4` 아이콘 배지, 무대 위 복원 패널·잠긴 온실 긴 카드·식물 선택 칩 줄 제거로 장면이 주인공; 도감은 `🔍 3/12` · `🌺 1/12` 배지와 짧은 카드.
- **빌드**: `versionCode 13`, `versionName "1.0.0-rc2"` — `downloads/glass-terra-v13-debug.apk`(v2 서명, v12 와 같은 디버그 인증서). `:core:test` 102개 · `:app:testDebugUnitTest` 106개(기존 94 + 신규 12) 통과.
- 상세 설계·모듈 표는 `docs/glass-terra-rules-v1.md` §44.

## v1.0.0-rc3 — v14 로비 v2.2 싱크 업 · 60fps 최적화

`v13` 실기 영상 피드백에 맞춰 초기 화면을 `v2.2_p3` 에 더 가깝게 다듬고, 로비·퍼즐·결과 팝업의 매 프레임 재구성과 할당·오버드로우를 걷어 냈다(규칙·밸런스 `core/` 와 저장 키는 그대로).

- **초기 화면 v2.2 싱크 업** (`ui/StageSelectScreen.kt` · `HubModel.kt` · `Buttons.kt`): 첫 진입 챕터를 `puzzleChapterForStage(nextStageToPlay())` 와 같은 함수(`hubChapterForStage`)에서 뽑아 항상 일치(스테이지 1 = 햇살 온실). 로고 아래 흰 챕터명 알약 제거 + `GLASS TERRA` 로고 37sp 입체(어두운 층·유리 그라디언트·금빛 타원 링). **3단 유리 돔 캐러셀** — 가운데 큰 돔 + 양옆 이전/다음 돔(`scale 0.62` · `alpha 0.78`), 양옆 돔이나 `<` `>` 탭으로 260ms 톡 튀어오르며 전환. 이름표·별/잠금 배지는 돔 받침대 앞 콤팩트 딥그린·금빛 리본(`Sunny Greenhouse` · `⭐ 12/30` / `🔒 잠김`)으로 이동. 상단 `? 🔊 ⚙ 🏆` · 좌우 화살표 · 보조 원형 버튼은 반투명 딥그린 유리 + 금빛 테두리(`GlassIconButton(deepGlass)`), `PLAY` 버튼 양끝에 꽃·잎사귀 장식.
- **60fps 최적화**: `StageSelectScreen` 돔 부유·전환은 `graphicsLayer`/Canvas 람다 안에서만 읽기, `ResultOverlay` 는 `Animatable` 등장 1초 후 재구성 0(`el: () -> Float`), `SunflowerButton`·`GreenhouseScreen` 탭/물주기/토스트·`AchievementToast` 의 컴포지션 clock 읽기 제거. 신규 `BoardSpriteCache` 로 유리 타일·빈 칸 패드를 `ImageBitmap` 스프라이트로 한 번만 구워 `drawImage` 로 찍고, `BoardCanvas`·`PuzzleBackdrop` 은 `drawWithCache` 로 기하·Path·브러시를 캐시, 파편·빛줄기 Path 는 `rewind` 재사용, `drawOutlinedText` Typeface 캐시. `GlassTerraApp` 은 로비·퍼즐에서 가려진 `GreenhouseBackground` 를 아예 구성하지 않고, 빛가루 26→14 · 보드 입자 20→12 · 빛줄기 4→3 및 가산광 남용을 줄였다.
- **빌드**: `versionCode 14`, `versionName "1.0.0-rc3"` — `downloads/glass-terra-v14-debug.apk`(v2 서명, v13 과 같은 디버그 인증서). `:core:test` 102개 · `:app:testDebugUnitTest` 111개(기존 106 + 신규 `LobbyCarouselV14Test` 5) 통과.
- 상세 설계·모듈 표는 `docs/glass-terra-rules-v1.md` §45.

## v1.0.0-rc4 — v15 로비 이름표 정리 · AI 3D 보석 타일 에셋 업그레이드

`v14` 실기기 영상에서 확인된 UI 겹침 2곳을 고치고, 퍼즐 보석 타일을 `images` 로 만든 **AI 3D 보석 에셋**으로 바꿔 보드·트레이·드래그 고스트·설명 시트까지 같은 에셋으로 통일했다(규칙·밸런스 `core/` 와 저장 키는 그대로).

- **로비 양옆 미니 돔 이름표 겹침 제거** (`ui/StageSelectScreen.kt` · `ui/HubModel.kt`): 3단 캐러셀의 양옆 이전/다음 돔(`compact`)은 이름표 리본을 숨기고 잠금/상태 배지(`⭐ 12/30` · `🔒`)만 남긴다(`hubShowsNameRibbon` · `hubDomeBadgeText`). 가운데 선택된 돔만 받침대 아래에 `Sunny Greenhouse` 같은 영문 이름표를 보여 주고, 잠긴 돔은 가운데·양옆 모두 중앙 자물쇠 배지(`🔒`)를 띄운다. 양옆 돔은 이름표 자리만큼의 빈 여백을 두어 받침대 높이를 가운데와 맞췄다.
- **온실 선택 화분 네모 테두리 → 금빛/유리 글로우** (`ui/GreenhouseScreen.kt`): 선택된 화분에 깔리던 반투명 네모 유리 패널(`glassPanel`)을 걷어 내고 `Modifier.selectedPotGlow` 로 화분 실루엣에 어울리는 둥근 금빛 후광 + 화분 몸통 가산광 + 부드러운 유리빛 아치 하이라이트만 은은하게 숨 쉬게 했다.
- **AI 3D 보석 타일 에셋 5종** (`res/drawable-nodpi/gem_{coral,mint,blue,gold,prism}.webp` · `tools/gem_cutout.py` · `tools/art/gem_*_raw.png`): 산호·민트·블루·골드 4색과 프리즘 보석을 `images` 로 생성(순백 배경, pointy-top 육각)하고 흰 배경만 flood-fill 로 지워 512×512 RGBA WebP 로 컷아웃(프리즘은 채도 보정).
- **`BoardSpriteCache` 통합** (`ui/GemArt.kt` · `ui/GemAssets.kt` · `ui/BoardSpriteCache.kt` · `ui/BoardCanvas.kt` · `ui/TrayCanvas.kt`): 앞면은 AI 보석 에셋을 육각 클립 안에 `drawImage` 로 얹고 유리 하이라이트·림만 덧칠하며, 스택 두께(1~9개) 옆면·수량 배지·색맹 보조 문양은 스프라이트에 한 번만 구워 60fps 캐시를 유지한다. 보드·트레이·드래그 고스트·색 선택 팝업·게임 설명 시트가 같은 에셋을 쓰고, 프리즘은 전용 에셋 + 회전하는 무지갯빛 링으로 구분한다. `drawGem` 직접 호출과 스프라이트 캐시 모두 폭발 임박(8~9개)에 금빛 배지 림 + 가산광 외곽 링·배지 테두리가 더 빠르고 밝게 맥동한다(`gemIsExplosionImminent` · `gemUrgentIntensity`).
- **빌드**: `versionCode 15`, `versionName "1.0.0-rc4"` — `downloads/glass-terra-v15-debug.apk`. `:core:test` 102개 · `:app:testDebugUnitTest` 115개(기존 111 + 신규 `V15PolishTest` 4) 통과.
- 상세 설계·모듈 표는 `docs/glass-terra-rules-v1.md` §46.

## v1.0.0-rc5 — v16 화려한 폭발·손맛·콤보 말풍선 대개편

`v15` 실기기 영상에서 남은 두 가지(연출이 밋밋하다는 아쉬움·`STAGE CLEAR!` 팝업 뒤 보드 비침)를 묶어, **옆 사람에게 보여 주고 싶어지는 퍼즐 손맛·폭발·콤보 연출**로 끌어올렸다(규칙·스테이지·점수 밸런스 `core/` 와 저장 키는 그대로).

- **타일 착지·합체 스프링 손맛** (`game/V16Juice.kt` · `game/GameSession.kt` · `ui/BoardCanvas.kt`)
  - 보드에 타일을 놓거나 기존 스택에 합칠 때, 폭발 파문 `+1` 이 도착할 때 타일이 **1.0 → 1.18(오버슈트) → 0.94(언더슈트) → 1.02 → 1.0** 탄성 스프링(`springScale`)으로 톡 튀어 오른다(착지 280ms · 합체/+1 320ms).
  - 착지 지점에서 보석 빛의 은은한 물결 링(`LandingRingFx` · `landingRingVisual`)이 퍼지며 잦아든다(합체·+1 은 더 크고 밝다).
  - 폭발 파문 `+1` 을 받는 인접 타일 위에 선명한 `+1` 플로팅 숫자(`FLOATER_KIND_PLUS_ONE`)가 톡 튀어 오르며, 타일 자체도 함께 팝 스프링으로 튄다.
- **화려한 다층 폭발·연쇄 이펙트** (`game/V16Juice.kt` · `game/Fx.kt` · `ui/BoardCanvas.kt` · `ui/GameScreen.kt`)
  - **짧은 임팩트 플래시** — 10개 폭발 순간 폭발 칸에서 하얀 코어→보석 빛 방사광+십자 섬광+4각 별이 번쩍인다(120~190ms, 연쇄가 오를수록 강하고 길다).
  - **카메라 펀치** — 폭발 순간 보드 전체(화면)가 살짝 부풀었다가 스프링처럼 돌아온다. 1연쇄 0.63% → 2연쇄 약 1.0% → 3연쇄 약 1.4% → 4연쇄 이상 약 2.0% 로 커진다.
  - **시간 기준 버그 수정** — v12부터 화면 흔들림·가장자리 플래시가 큐 시각(tickMs)과 벽시계(`clock.nowMs`)를 섞어 비교해 **한 번도 움직이지 않던 문제**를 고쳐, 흔들림(1.6dp→5.0dp)·가장자리 프리즘 플래시가 이제 실제로 재생된다.
  - **이중 충격파 링** — 폭발 중심에서 ① 보석 색상의 밝은 빛 링이 빠르게 팽창하고, ② 살짝 늦게 외곽 유리 광채 링(흰빛+보석 후광)이 따라 퍼지며 사라진다(`BlendMode.Plus`). 연쇄(strength≥2)는 기존 무지개 프리즘 링·부챗살 광선과 함께 겹친다.
  - **인접 6칸 빛줄기·파문 궤적** — `+1` 이 전파되는 이웃 칸을 향해 가산광 빔 글로·꼬리에서 머리로 밝아지는 빛줄기·화살촉 쐐기·4각 별 머리가 꽂히며, 어느 칸에서 연쇄가 시작되는지 눈으로 보인다.
  - **유리 슬리버 + 4각 별빛 스파클 폭죽** — 길쭉한 삼각 유리 슬리버(kind 7, 회전·반사광)와 반짝이는 4각 별빛 스파클(kind 6)이 공기 저항(`ParticleFx.drag`)으로 감속하며 사방으로 흩어진다(연쇄 상한 5에서 22~26개). 기존 v10 파편(kind 0)·v12 황금/무지개 스파크(kind 4·5)는 유지하되 파편에도 감속을 넣었다. 별 Path 는 재사용 버퍼(`buildStarInto` · `drawStarFx`)로 매 프레임 할당을 없앴다.
- **통통 튀는 게임풍 입체 콤보 말풍선** (`game/ComboFx.kt` · `ui/ComboOverlay.kt` · `ui/GameScreen.kt`)
  - 1연쇄 단발 폭발은 가벼운 흰빛 `BLAST!`, 2연쇄는 금빛 `2 COMBO! ✨`, 3연쇄는 에메랄드·무지개 `3 COMBO! 🌈`, 4연쇄 이상은 대형 황금 배너 `MEGA CHAIN xN! 💎`.
  - 두꺼운 어두운 외곽선 + 금빛/무지개 테두리 + 윗면 유리 광택/하이라이트 + 말꼬리 + 등급별 별가루(4연쇄 이상은 회전 빛살+큰 별)로 그린 캡슐 말풍선이 보드 위쪽 가운데에서 **0.42 → 1.18 → 0.94 → 1.0** 스프링으로 팡 튀어 오르며 좌우로 통통 흔들린다(최대 7°). 연쇄 묶음 요약 점수(`+600`)는 말풍선 아래 금빛 숫자로 붙는다.
  - 평면 텍스트였던 v12 플로팅 콤보·`N연쇄!` 배너를 대체했고, 말풍선도 타임라인 tick 기준으로 그려 실제로 보인다.
- **`STAGE CLEAR!` 팝업 비침 수정** (`ui/ResultOverlay.kt` · `ui/GlassStyle.kt`)
  - 팝업 전체에 걸려 있던 `alpha 0.72` 레이어를 걷어 내고, **어두운 스크림을 `alpha 0.68`** 로 따로 깔아 뒤 퍼즐 보드·숫자를 확실하게 눌렀다.
  - 팝업 카드는 새 `creamPanel(solid = true)`(`glassPanel(solidBody = true)`)로 **바탕을 완전 불투명 크림 유리**로 채워 보드가 카드 너머로 비치지 않는다.
- **빌드**: `versionCode 16`, `versionName "1.0.0-rc5"` — `downloads/glass-terra-v16-debug.apk`(v2 서명 · v15 와 같은 디버그 인증서 SHA-256 `1c0db064…2e0b6`, 20,058,912 bytes · SHA-256 `1be9723e…f4e8f`). `:core:test` 102개 · `:app:testDebugUnitTest` 133개(기존 115 + 신규 `V16JuiceTest` 14 · `V16PolishTest` 3 · `ComboFxTest` 말풍선 테스트 +1) 통과.
- 상세 설계·모듈 표는 `docs/glass-terra-rules-v1.md` §47.
