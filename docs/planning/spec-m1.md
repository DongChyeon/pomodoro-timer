> **이력 문서 (2026-12-13 작성).** 초기 컨셉은 토마토 주방 타이머였고, 이후 비주얼 타이머 원판 디자인(2026-12-20)과 Android 네이티브 전환으로 바뀌었습니다. 현재 상태는 루트 `README.md`, `CLAUDE.md`, `docs/concept-decision.md`를 기준으로 보세요.

# Deep Interview Spec: 플립 커버 화면용 실물감 토마토 뽀모도로 타이머 (웹/PWA)

## Metadata
- Interview ID: di-pomodoro-flip-20261213
- Rounds: 7 (+ Round 0 topology)
- Final Ambiguity Score: 15.9%
- Type: greenfield
- Generated: 2026-12-13
- Threshold: 0.2
- Threshold Source: default
- Initial Context Summarized: no
- Status: PASSED — pending approval

## Clarity Breakdown
| Dimension | Score | Weight | Weighted |
|-----------|-------|--------|----------|
| Goal Clarity | 0.88 | 0.40 | 0.352 |
| Constraint Clarity | 0.85 | 0.30 | 0.255 |
| Success Criteria | 0.78 | 0.30 | 0.234 |
| **Total Clarity** | | | **0.841** |
| **Ambiguity** | | | **0.159** |

## Topology
| Component | Status | Description | Coverage / Deferral Note |
|-----------|--------|-------------|--------------------------|
| 커버 화면 레이아웃 | active | Galaxy Z Flip 6 이후(3.4", 720×748, 좌하단 듀얼 카메라 노치형 "폴더" 모양) ~ Z Flip 7 이후(4.1", 948×1048, 하단 카메라 홀 전면형) 커버 디스플레이 비율에 최적화 | AC-L1~L6 |
| 실물감 타이머 UI/인터랙션 | active | 토마토 주방 타이머를 SVG/CSS로 사실적으로 재현, 드래그로 감는 조작감, 뽀모도로 사이클 | AC-T1~T12, AC-R1~R6 |
| 모바일 이식 | deferred | 안드로이드 네이티브 앱(Capacitor 예정) | 사용자 결정(2026-12-13): 웹 구현 후 진행. 단, 이식 용이한 구조(저장소 인터페이스, 종료 시각 기반 상태)는 이번 범위에 포함 |

## Goal
Z Flip 6/7 이후 기종의 **접힌 상태 커버 디스플레이**(거의 정사각형, 하단 카메라 영역 존재)를 화면 전체로 쓰는 PWA 뽀모도로 타이머를 만든다. 화면 중앙의 **사실적인 토마토 주방 타이머 다이얼을 손가락으로 돌려** 시간을 설정하면 즉시 시작되며, 1분 단위 딸깍 걸림·햅틱·관성 있는 다이얼 복귀로 실물 같은 조작감을 준다. 집중이 끝나면 벨+진동으로 알리고, 사용자가 다시 다이얼을 돌려 휴식을 시작하며 이때 휴식 시간 위치에 자석처럼 스냅되는 가이드를 제공한다. 데스크톱에서는 Flip 6/7 커버 화면 프레임을 전환하며 미리 볼 수 있는 개발용 프리뷰를 제공한다.

## Constraints
- **스택:** React + TypeScript + Vite. 정적 사이트, 서버/계정 없음.
- **렌더링:** 토마토는 SVG + CSS(그라디언트, 하이라이트, 그림자, 재질감)로 입체 표현. Three.js/WebGL 등 3D 엔진 사용 안 함.
- **배포 형태:** PWA(manifest `display: fullscreen`/`standalone`, 서비스워커로 오프라인 동작). 실기기에서는 홈 화면에 추가 → 커버 화면(굿락 MultiStar 등 허용 설정)에서 전체화면 실행.
- **레이아웃:** 단일 반응형 레이아웃 + 기기별 카메라 회피 영역(safe zone) 프로필 교체 방식. 기기 프로필: `flip6-cover`, `flip7-cover`, (fallback) `generic-square`.
- **저장:** `storage.get/set` 등 얇은 저장소 인터페이스 뒤에 localStorage 구현. 네이티브 이식 시 Capacitor Preferences로 구현 교체.
- **타이머 상태:** 남은 초가 아니라 **종료 예정 시각(epoch ms) + 세션 종류 + 설정 길이**로 저장. 화면 표시/복원은 항상 `endAt - now`로 계산.
- **화면 유지:** 실행 중 Screen Wake Lock API 사용(미지원 시 무시하고 동작).
- **조작:** 시작 버튼 없음 — 다이얼을 감는 행위가 곧 시작. 설정은 길게 누르기(long-press)로 진입.
- **소리:** 종료 시 기계식 벨 1회 + 진동(Vibration API), 소리 끄기 옵션. 째깍 소리는 기본 꺼짐(설정으로 켤 수 있음). 오디오는 사용자 제스처 이후 Web Audio로 언락.
- **기본 뽀모도로 값:** 집중 25분, 짧은 휴식 5분, 4회 집중마다 긴 휴식 15분(설정에서 변경 가능). 다이얼 최대 60분.

## Non-Goals
- 모바일 네이티브 앱 구현(Capacitor 포장, 네이티브 알림) — 다음 단계
- 앱이 백그라운드/종료 상태일 때 푸시 알림
- 웹 PWA 데이터의 네이티브 앱 이전
- 날짜별 기록/통계 화면(오늘 완료 세션 수만 유지)
- 3D 엔진 기반 렌더링, 펼친(메인) 화면 전용 레이아웃 최적화
- 계정, 동기화, 서버

## Acceptance Criteria

### 커버 레이아웃 (L)
- [ ] AC-L1: `flip6-cover`(720×748 비율) 및 `flip7-cover`(948×1048 비율) 프로필에서 스크롤 없이 화면 전체를 사용하며, 토마토 다이얼이 카메라 회피 영역과 겹치지 않는다.
- [ ] AC-L2: 다이얼은 safe zone 내에서 가능한 최대 크기(가용 영역 짧은 변의 ≥ 80%)로 표시된다.
- [ ] AC-L3: 상태 표시(집중/휴식 모드, 세션 점 ●●○○)는 카메라를 피한 여백에만 배치되며 다이얼을 가리지 않는다.
- [ ] AC-L4: 기기 프로필은 URL 파라미터/개발 프리뷰에서 전환 가능하고, 실기기에서는 뷰포트 크기 기반으로 자동 선택된다(fallback: generic-square).
- [ ] AC-L5: 데스크톱 개발 프리뷰에서 Flip 6 / Flip 7 커버 화면 실루엣(카메라 위치 포함) 프레임을 토글해 볼 수 있다.
- [ ] AC-L6: PWA로 설치 시 주소창 없이 전체화면으로 실행된다(manifest 검증, Lighthouse PWA installable 통과).

### 실물감 타이머 (T)
- [ ] AC-T1: 토마토 몸체·꼭지(잎)·눈금 링이 SVG/CSS로 그려지며 광택 하이라이트, 드롭 섀도, 재질 그라디언트로 입체감이 있다.
- [ ] AC-T2: 윗부분(다이얼)을 원형 드래그로 돌려 시간을 설정할 수 있고, 각도→분 변환이 정확하다(0~60분).
- [ ] AC-T3: 1분 단위로 디텐트(딸깍 걸림)가 있으며 각 디텐트마다 짧은 햅틱(지원 시)이 발생한다.
- [ ] AC-T4: 손을 떼면 즉시 카운트다운이 시작되며 다이얼이 실제 남은 시간에 맞춰 0을 향해 부드럽게 회전한다.
- [ ] AC-T5: 실행 중 다이얼을 다시 잡으면 시간을 재조정할 수 있고, 0으로 되돌리면 취소된다.
- [ ] AC-T6: 집중 종료 시 벨 + 진동이 발생하고 화면에 완료 상태가 표시되며 세션 점이 하나 채워진다.
- [ ] AC-T7: 집중 종료 후 다이얼을 돌리면 휴식 시간(짧은 휴식 5분 / 4회째 이후 15분) 위치에 자석 스냅 가이드가 나타나고, 그 위치에서 놓으면 휴식으로 시작된다.
- [ ] AC-T8: 휴식 종료 후에는 집중 시간(25분) 위치에 동일한 스냅 가이드가 나타난다.
- [ ] AC-T9: 길게 누르면 설정(집중/짧은 휴식/긴 휴식 길이, 긴 휴식 간격, 소리 on/off, 째깍 소리 on/off, 진동 on/off)에 진입한다.
- [ ] AC-T10: 째깍 소리는 기본 꺼짐이며 켜면 실행 중 재생된다. 벨소리는 끌 수 있다.
- [ ] AC-T11: 저사양 기기에서도 드래그·회전 애니메이션이 체감상 끊기지 않는다(목표 60fps, 실행 중 불필요한 리렌더 없음).
- [ ] AC-T12: 사용자가 재미있어할 기믹을 최소 1개 이상 포함한다(예: 다이얼을 세게 튕기면 관성으로 돌다 멈춤, 완료 시 토마토가 살짝 흔들림, 기기 기울기에 따른 하이라이트 이동 등 — 구현자 재량, 성능 기준 AC-T11 준수).

### 신뢰성/저장 (R)
- [ ] AC-R1: 실행 중 Wake Lock으로 화면이 꺼지지 않는다(미지원 브라우저에서는 오류 없이 동작).
- [ ] AC-R2: 앱을 벗어났다 돌아오거나 새로고침해도 남은 시간이 ±1초 이내로 정확히 복원된다.
- [ ] AC-R3: 부재 중 타이머가 끝났다면 복귀 시 완료 상태로 표시되고 세션 수가 올바르게 반영된다.
- [ ] AC-R4: 설정, 진행 중 타이머 상태, 오늘 완료한 세션 수가 저장소 인터페이스를 통해서만 영속화된다(직접 localStorage 호출은 구현체 1곳).
- [ ] AC-R5: 날짜가 바뀌면 오늘 세션 수가 초기화된다.
- [ ] AC-R6: 오프라인 상태에서도 설치된 PWA가 실행된다.

### 검증 방법
- 타이머 로직(각도↔분 변환, 디텐트, 스냅, 사이클 전이, 종료시각 복원, 날짜 리셋)은 단위 테스트로 검증.
- 레이아웃은 두 기기 프로필 뷰포트에서 스크린샷 비교(Playwright 등)로 safe zone 침범 여부 확인.
- 최종적으로 실기기 커버 화면에서 PWA 수동 확인.

## Assumptions Exposed & Resolved
| Assumption | Challenge | Resolution |
|------------|-----------|------------|
| 최적화 대상은 Flip 7 하나 | Round 0 | Flip 6 이후 ~ Flip 7 이후 모두 지원 |
| '실물감'의 대상 | Round 1 | 토마토 주방 타이머 |
| 웹은 일반 브라우저로 실행 | Round 2 (PWA 설명 포함) | PWA 전체화면 + 데스크톱 프리뷰 |
| 소리가 실물감 필수 요소 | Round 3 | 필수는 조작감+입체 외관. 소리는 종료 벨만 기본, 째깍은 옵션. 기믹은 재량 |
| 뽀모도로 앱엔 버튼/숫자가 필요 (반대 관점) | Round 4 | 다이얼 + 최소 상태 표시, 버튼 없음 |
| 사이클은 자동 전환 | Round 5 | 사용자가 직접 감기 + 자석 가이드 |
| 실물감엔 3D 엔진 필요 (단순화) | Round 6 | SVG/CSS로 충분, React+Vite |
| 영속 데이터가 네이티브 이식을 어렵게 함 | Round 7 | 저장소 인터페이스 + 종료시각 저장으로 해결, 데이터 이전은 비범위 |

## Technical Context
- Greenfield (빈 저장소). 제안 구조: `src/domain/`(타이머 상태머신, 각도/시간 수학 — UI 무관 순수 TS), `src/storage/`(인터페이스 + localStorage 구현), `src/devices/`(기기 프로필·safe zone), `src/components/Tomato/`(SVG 다이얼), `src/audio/`, `src/preview/`(데스크톱 프레임).
- 기기 스펙(공개 사양 기준): Flip 6 커버 3.4" 720×748, Flip 7 커버 4.1" 948×1048. 실제 CSS 뷰포트 크기와 카메라 위치는 구현 시 실기기 또는 공개 자료로 재확인 필요.
- 모바일 이식 시 Capacitor + Preferences + Local Notifications(종료시각으로 예약) 경로를 전제.

## Ontology (Key Entities)
| Entity | Type | Fields | Relationships |
|--------|------|--------|---------------|
| TomatoDial | core domain | angle, minutes, detent, isDragging | 설정 → PomodoroSession 시작 |
| PomodoroSession | core domain | kind(focus/short/long), durationMin, endAt, status | Cycle에 속함 |
| Cycle | core domain | completedFocusCount, longBreakInterval, todayDate | 다음 세션 종류 결정, SnapGuide 제공 |
| SnapGuide | supporting | targetMinutes | Cycle이 계산, TomatoDial에 표시 |
| CoverScreen / DeviceProfile | supporting | id, aspect, safeZones(camera cutouts) | 레이아웃 결정 |
| StatusIndicator | supporting | mode, sessionDots | Cycle을 표시 |
| Settings | supporting | focus/short/long 길이, interval, sound, tick, vibration | Storage로 영속 |
| StorageAdapter | supporting | get, set | localStorage(웹) / Preferences(네이티브) |
| PWAShell | supporting | manifest, serviceWorker, wakeLock | 앱 실행 환경 |
| Gimmick | supporting | type | TomatoDial 연출 |

## Ontology Convergence
| Round | Entity Count | New | Changed | Stable | Stability Ratio |
|-------|-------------|-----|---------|--------|----------------|
| 1 | 3 | 3 | - | - | N/A |
| 2 | 5 | 2 | 0 | 3 | 60% |
| 3 | 6 | 1 | 0 | 5 | 83% |
| 4 | 7 | 1 | 0 | 6 | 86% |
| 5 | 8 | 1 | 0 | 7 | 88% |
| 6 | 9 | 1 | 0 | 8 | 89% |
| 7 | 10 | 1 | 0 | 9 | 90% |

## Interview Transcript
<details>
<summary>Full Q&A (Round 0 + 7 rounds)</summary>

### Round 0 — Topology
**Q:** 커버 레이아웃 / 실물감 타이머 / 모바일 이식 3개 구성, 모바일 미루기?
**A:** 모바일은 웹 이후로 미룸. 레이아웃은 Flip 7 이후 및 Flip 6 이후 화면 모두 최적화.

### Round 1 — 실물감 타이머 / Goal
**Q:** 어떤 실물을 재현? **A:** 토마토 주방 타이머. **Ambiguity:** 64.5%

### Round 2 — 커버 레이아웃 / Constraints
**Q:** 실행 환경? (PWA 설명 요청 후 재질문) **A:** PWA + 데스크톱 미리보기. **Ambiguity:** 53.5%

### Round 3 — 실물감 타이머 / Criteria
**Q:** 필수 실물감 요소? **A:** 돌리는 조작감, 사실적 입체 외관, 재밌는 기믹은 추가 가능. **Ambiguity:** 43.5%

### Round 4 — 커버 레이아웃 / Contrarian
**Q:** 다이얼 + 카메라 피한 최소 상태 표시, 버튼 없이 감아서 시작? **A:** 예. **Ambiguity:** 35%

### Round 5 — 실물감 타이머 / Goal·Criteria
**Q:** 휴식은 직접 감기 + 자석 가이드? **A:** 예. **Ambiguity:** 30%

### Round 6 — 레이아웃+기술 / Simplifier
**Q:** React+TS+Vite, SVG/CSS(3D 없음), 로컬 저장, safe zone 프로필? **A:** 예. **Ambiguity:** 24%

### Round 7 — 실물감 타이머 / Criteria
**Q:** Wake Lock, 종료시각 기반 복원, 벨+진동, 저장소 인터페이스, 푸시 제외? (영속 데이터·이식 질문에 답변 후 재질문) **A:** 예. **Ambiguity:** 15.9%
</details>
