> **이력 문서 (2026-12-13 작성).** 초기 컨셉은 토마토 주방 타이머였고, 이후 비주얼 타이머 원판 디자인(2026-12-20)과 Android 네이티브 전환으로 바뀌었습니다. 현재 상태는 루트 `README.md`, `CLAUDE.md`, `docs/concept-decision.md`를 기준으로 보세요.

# RALPLAN: 플립 커버 화면용 실물감 토마토 뽀모도로 (웹/PWA)

- Status: **FINAL v3 — consensus reached (Architect APPROVE, Critic APPROVE, iteration 2) — `pending approval`** (실행 승인 전 코드 변경 없음)
- Source spec: `.omc/specs/deep-interview-flip-cover-tomato-pomodoro.md`
- Mode: consensus, RALPLAN-DR short
- Priority directive (user, 2026-12-13): **웹을 통한 디자인 컨셉 확인이 최우선.** 첫 게이트 = Flip 6/7 커버 프리뷰 + 실기기에서 토마토 외관과 감는 조작감 확인. 사이클·저장·PWA·신뢰성은 이후.

> Greenfield: 아래 파일 경로는 모두 **신규 생성 예정** 경로다(현재 저장소에는 `.omc/`만 존재).

---

## 1. Requirements Summary
- React + TypeScript + Vite 정적 웹앱 → 이후 PWA → 이후 Capacitor. 서버 없음.
- 토마토 주방 타이머를 레이어드 SVG(+선택적 래스터 텍스처)로 사실적으로 렌더링. 원형 드래그로 0–60분 감기(시계방향), 1분 디텐트 + 햅틱, 놓으면 반시계방향으로 풀리며 카운트다운.
- 커버 화면 프로필: `flip6-cover`, `flip7-cover`, `generic-square`. 단일 레이아웃 + 프로필 데이터(디스플레이 마스크 + 장애물).
- 데스크톱 개발 프리뷰: 기기 실루엣 프레임 토글.
- 이후: 뽀모도로 사이클(25/5/15, 4회), 자석 스냅 가이드, 최소 상태 표시, 벨+진동, 설정(long-press), 저장소 인터페이스, endAt 기반 복원, Wake Lock, PWA 오프라인.

## 2. RALPLAN-DR Summary

### Principles
1. **Concept-first, not throwaway** — 첫 게이트는 빠르게, 단 최종 코드베이스 위에서(버리는 목업 금지).
2. **Domain is pure** — 시간/각도/사이클 로직은 React·DOM·rAF 무관 순수 TS. 단위 테스트 가능, 네이티브 이식 시 재사용.
3. **Physical truth over decoration** — 실행 중 다이얼 각도는 항상 `remaining(endAt, now)`에서 파생. 애니메이션은 상태를 소유하지 않는다.
4. **Small-screen performance budget** — 회전 중 React 리렌더 0회; 회전 레이어는 독립 합성 레이어.
5. **Device differences are data** — 기종 차이는 프로필 데이터로만 표현.

### Decision Drivers (top 3)
1. 사용자가 **가장 빨리** 실물감(외관+조작감)을 판단할 수 있어야 함 — **M1a 타임박스: 실기기 첫 데모까지 ≤ 2일**.
2. 3.4"–4.1" 커버 화면 실기기에서 끊김 없는 드래그/회전.
3. 이후 Capacitor 이식 시 재작업 최소화.

**Acknowledged tension — P1 vs Driver 1:** 단일 HTML 파일이 첫 데모까지는 가장 빠르다. 그러나 M1a 결과물(dialMath, DialController, 레이어 구조)은 전부 제품 코드로 남으므로 Vite 스캐폴드 비용(수십 분)을 감수한다. 타임박스(≤2일)로 P1이 Driver 1을 잠식하지 않도록 통제하고, M1a 범위에서 비게이트 작업은 모두 M1b로 미룬다.

### Viable Options

**D1. 토마토 렌더링 방식**
| Option | Pros | Cons |
|---|---|---|
| **A. 레이어드 SVG(그라디언트) + CSS 그림자** (favored base) | 해상도 무관, 파라미터 조정 빠름, 번들 작음 | SVG만으로는 미세 질감·사실감 상한이 낮음; filter는 모바일 GPU 비용 |
| B. 래스터 레이어(몸체 텍스처 WebP) + SVG 눈금 | 사실감 상한 높음, 런타임 비용 낮음(정적 이미지) | 에셋 제작 필요, 색/형태 반복 수정 느림 |
| C. Canvas 2D | 픽셀 제어 자유 | 히트테스트·접근성 직접 구현, 이점 대비 비용 과다 → 기각 |
→ **A를 기반으로 하되 M1a에서 B를 실제로 시험한다**: 변형 3종 중 1종은 래스터 텍스처 몸체(절차적 노이즈를 캔버스로 1회 베이크 → `<image>`; 외부 툴 불필요). 사용자 게이트에서 A와 B의 사실감을 직접 비교해 결정. **전환 트리거:** 실기기 측정에서 SVG 변형의 드래그 중 p95 프레임 시간 > 20ms이거나 사용자가 SVG 변형의 사실감을 거부하면 B 채택.

**D2. 첫 게이트 결과물 형태**
| Option | Pros | Cons |
|---|---|---|
| **A. Vite 스캐폴드 위 단일 화면 + 실질적으로 다른 변형 3종 + 조작감 튜닝 패널** (favored) | 결과물이 제품 코드가 됨; 외관·조작감을 실기기에서 튜닝하며 판단 | 스캐폴드 설정 비용(소) |
| B. 단일 HTML 파일 + Pointer Events | 첫 데모가 가장 빠름; 조작감 검증도 가능 | 게이트 통과 후 TS/모듈/테스트 구조로 재작성 필요 → P1 위반 |
| C. Figma 시안 선행 | 외관 합의 쉬움 | 조작감(핵심 요구) 검증 불가 |
→ A 채택. B는 조작감 검증은 가능하나 재작성 비용(P1)이 스캐폴드 비용보다 크므로 기각. C는 조작감 검증 불가로 기각.

**D3. 드래그 제스처 구현**
| Option | Pros | Cons |
|---|---|---|
| **A. Pointer Events + 자체 회전 수학 + 단일 DialController** (favored) | 의존성 0, 디텐트/관성/하드스톱 완전 제어, 테스트 쉬움 | pointercancel·멀티터치·touch-action 직접 처리 |
| B. `@use-gesture/react` | 제스처 엣지케이스 처리 검증됨 | 원형 회전·디텐트 수학은 어차피 자체 작성; React 바인딩이 단일 writer 구조와 맞지 않음 |
→ A 채택. 엣지케이스는 명세로 커버(M1a-6).

## 3. Architecture (모든 마일스톤 공통)

```
src/
  domain/            # 순수 TS (React/DOM/rAF 금지)
    dialMath.ts      # 누적 각도, 언랩, 클램프, 디텐트, 분↔각도
    session.ts       # Session {kind, durationMin, endAt}, remaining(session, now)
    pomodoro.ts      # (M2) 사이클 리듀서
    snap.ts          # (M2) 자석 스냅
  dial/
    DialController.ts  # 명령형, React 무관. 회전 transform의 **유일한 writer**
    feelParams.ts      # 디텐트 강도, 오버슈트, 햅틱 ms, 관성 마찰, 드래그 비율 (기본값 + 튜닝)
  ui/
    ticker.ts        # rAF 루프 (DialController 'running' 모드에서만 사용)
  devices/
    profiles.ts      # {id, label, physicalPx, displayMask, obstacles: (Circle|RoundedRect)[], source}
    DeviceContext.tsx
  layout/
    CoverLayout.tsx  # 컨테이너 크기(ResizeObserver) 기준 배치, window/vw 사용 금지
    dialPlacement.ts # M1a: 프로필별 수동 중심/반지름 / M1b: 일반 fitDial
  components/Tomato/
    Tomato.tsx       # 정적 레이어 <svg>(Body/Shadow/Pointer) + 회전 레이어 <div will-change:transform><svg>(DialRing+Stem)
    variants.ts
  platform/
    haptics.ts       # navigator.vibrate 래퍼 → 이후 Capacitor Haptics로 교체
  preview/
    DevicePreview.tsx
  debug/
    DebugPanel.tsx   # ?debug=1
```

**DialController 상태:** `idle | dragging | inertia | running | done`. 전이: `idle→dragging`(잡기), `dragging→inertia|running|idle`(놓기: 고속/일반/0), `inertia→running|idle`(정착), `running→dragging`(재잡기), `running→done`(remaining=0), **`done→dragging`(잡기 — M2의 wind→next가 이 전이를 사용)**.
- `dragging`: 포인터 → 누적 각도 → 클램프 → 디텐트 → transform 기록, 디텐트 통과 시 `haptics.tick(ms)`.
- 놓기 → 속도가 임계 이상이면 `inertia`(마찰 감속, 디텐트에 정착) → **정착 후에만** `session.endAt = now + minutes*60000` 생성 → `running`.
- `running`: ticker가 `remaining(session, now)` → 각도 → transform. 다시 잡으면 `dragging`(현재 각도에서 이어서), 0에서 놓으면 취소(`idle`).
- React에는 이산 이벤트만 전달: `onStart(session)`, `onCancel()`, `onDone(session)`.

**회전 방향/범위:** 감기 = 시계방향(숫자 링이 고정 지시 마커 기준으로 회전), 실행 = 반시계방향으로 0을 향해 풀림. 범위는 **누적(언랩) 각도 0–360°**로 추적하고 0과 360(=60분)에서 하드스톱 — 경계를 넘는 포인터 움직임은 무시(모듈로 래핑 금지). **하드스톱 이후 슬립 규칙:** 고정된 동안 손가락 기준각을 매 이벤트마다 재고정(re-anchor)하므로, 손가락이 역방향으로 움직이는 즉시 다이얼이 따라 움직인다(실물 타이머의 '스토퍼에 걸린 뒤 되돌리기'와 동일한 체감, 손가락-숫자 정렬은 의도적으로 포기).
**재잡기 스냅:** 실행 중 재잡기 시 현재(비디텐트) 각도에서 시작하고, 포인터 이동이 4px 이상 발생한 뒤부터 디텐트 스냅 적용(잡는 순간 최대 3° 점프 방지).

## 4. Milestones & Implementation Steps

### M1a — 컨셉 게이트 프로토타입 (최우선, 타임박스 ≤ 2일)
목표: 데스크톱 프리뷰 + **실기기 커버 화면 브라우저**에서 외관과 조작감을 확인·튜닝하고 사용자가 변형과 조작감 파라미터를 선택.

1. **스캐폴드**: `npm create vite@latest . -- --template react-ts`, Vitest. `vite.config.ts`에 `server.host: true`.
2. **프로필 데이터(초안)**: `src/devices/profiles.ts` — 물리 해상도(Flip 6 720×748, Flip 7 948×1048), `displayMask`(Flip 6 폴더형 외곽 / Flip 7 둥근 사각 전면), `obstacles`(카메라 렌즈 Circle들). 좌표는 공개 사양·제품 이미지 기반 비율 값, `source` 필드에 출처 기록. **M1a에서는 `?device=flip6|flip7|generic`로만 선택**(자동 감지는 M1b).
3. **배치(M1a 단순형)**: `src/layout/dialPlacement.ts` — 프로필별 수동 지정 `{cx, cy, r}`(비율). `CoverLayout`은 컨테이너 크기 기준으로 스케일, 프로필은 `DeviceContext`로 주입.
4. **데스크톱 프리뷰(기본형)**: `DevicePreview.tsx` — 기기 실루엣 + 카메라 그래픽 + 디스플레이 마스크 안에 앱 렌더, 기기 토글. (실제 mm 크기 토글은 M1b)
5. **토마토 렌더링 + 변형 3종(실질적으로 다른 접근)**: 
   - (a) **Glossy SVG** — 강한 스페큘러 하이라이트, 선명한 레드 플라스틱
   - (b) **Matte vintage SVG** — 낮은 채도, 부드러운 확산광, 눈금 인쇄 마모 느낌
   - (c) **Raster-textured hybrid** — 절차적 노이즈 + 라이팅을 캔버스로 베이크한 몸체 텍스처 `<image>` + SVG 눈금(D1-B 시험). **베이크 해상도 = 컨테이너 크기 × devicePixelRatio**, 컨테이너 리사이즈 시 재베이크(Flip 7 고DPR 흐림 방지).
   - 레이어: 정적 `<svg>`(Body, Shadow, Pointer) + 회전 `<div style="will-change:transform">` 안의 `<svg>`(DialRing, Stem). **회전 레이어에 SVG filter 금지.**
6. **회전 수학 + 드래그**: `domain/dialMath.ts`(`pointerToAngle`, `unwrapDelta`, `accumulate(total, delta)` with 0/360 하드스톱, `snapToDetent(total, 6°)`, `angleToMinutes`/`minutesToAngle`), `dial/DialController.ts`. 상호작용 명세:
   - 드래그 시작 영역: 회전 링의 **환형 영역(반지름 25%–100%)**. 중앙 꼭지(Stem)는 링과 함께 회전하는 **시각 요소**이며 드래그 시작점이 아님. **중심 데드존**: 반지름 25% 이내 터치는 무시(각도 불안정).
   - **다이얼/앱 표면**(디버그 패널 제외)에 `touch-action: none`, `user-select: none`, `contextmenu`·`selectstart` preventDefault; 문서 루트에 `overscroll-behavior: none`(풀투리프레시 방지). 디버그 패널은 스크롤 가능 유지.
   - `setPointerCapture`, 단일 포인터만 추적(추가 포인터 무시), `pointercancel` → 현재 각도에서 놓기와 동일 처리.
   - 디텐트 통과 시 `haptics.tick(feel.hapticMs)` + 오버슈트 시각 피드백.
7. **관성(M1a의 유일한 기믹)**: 놓을 때 각속도 > 임계 → 마찰 감속 → 디텐트 정착 → 하드스톱 존중 → 정착 후 세션 시작.
8. **카운트다운(메모리 전용)**: `domain/session.ts` `remaining()` 순수 + `ui/ticker.ts`. 세션 형태는 M2와 동일한 `{kind:'focus', durationMin, endAt}`.
9. **조작감 튜닝 패널** `debug/DebugPanel.tsx`(`?debug=1`): 변형/기기 전환, **디텐트 강도(스냅 세기), 오버슈트 진폭·지속시간, 햅틱 ms(5–30), 관성 마찰, 드래그-회전 비율** 실시간 슬라이더, **"현재 파라미터 JSON 복사"** 버튼. 기기 진단 표시: `innerWidth×innerHeight`, `screen.width×height`, `devicePixelRatio`, 계산된 `screen×DPR`. **Safe-zone 오버레이** 토글(장애물·마스크를 붉게 표시). 수동 오버라이드는 URL/sessionStorage만 사용(localStorage 금지, AC-R4 대비).
10. **렌더 풋프린트 검사(개발용)**: 디버그 모드에서 Tomato 전체(몸체+꼭지+그림자 + 최대 오버슈트 시)의 `getBoundingClientRect`/원 근사가 장애물·마스크 밖으로 나가면 콘솔 경고 + 오버레이 강조.
11. **실기기 접속 최소 설정 문서** `docs/device-setup.md`(M1a 포함): 같은 Wi-Fi → `npm run dev` → 커버 화면에서 브라우저 실행(굿락 MultiStar "커버 화면에서 앱 허용"에 Chrome/삼성 인터넷 추가) → `http://<PC-IP>:5173/?device=flip7&debug=1`. 원격 측정: USB 디버깅 + 데스크톱 `chrome://inspect`.
12. **테스트**: `domain/dialMath.test.ts` — 359°→1° 델타 = +2°, 1°→359° = −2°; 60분 초과 감기 시 360°에서 고정(래핑 없음); 0 미만 고정; 하드스톱 후 역방향 즉시 이동(re-anchor); 디텐트 6° 스냅; 분↔각도 왕복. `domain/session.test.ts` — remaining 경계(음수→0). `dial/DialController.test.ts` — 가짜 시계/가짜 transform sink로 상태 전이 전부 검증(특히 **관성 정착 전에는 세션 미생성**, 0에서 놓으면 idle, done→dragging, 재잡기 4px 전 스냅 없음).

**M1a Acceptance Criteria**
- [ ] AC-M1a-1: `?device=flip6|flip7|generic` 세 프레임 모두 데스크톱 프리뷰에서 렌더되고, safe-zone 오버레이 상태에서 렌더 풋프린트 경고 0건(최대 오버슈트 포함).
- [ ] AC-M1a-2: 각 프로필에서 다이얼(회전 링 외곽) 지름 ≥ 디스플레이 마스크 내접 정사각형 한 변의 80%. (스펙 AC-L2의 명확화 제안 — **사용자 게이트에서 정의 확인**. AC-M1a-1(비침범)과 충돌 시 **비침범이 우선**하며, 그 경우 해당 프로필의 실측 최대 지름을 기록하고 기준을 그 값으로 하향)
- [ ] AC-M1a-3: dialMath 단위 테스트 전부 통과(위 12 항목).
- [ ] AC-M1a-4: 드래그로 0–60분 설정, 1분 디텐트, 60에서 하드스톱, 놓으면(관성 정착 후) 카운트다운 시작, 다이얼이 실제 남은 시간대로 0을 향해 회전, 재잡기 재조정, 0에서 놓으면 취소.
- [ ] AC-M1a-5: 실기기 커버 화면 브라우저에서 드래그 중 스크롤/풀투리프레시/텍스트 선택/컨텍스트 메뉴가 발생하지 않는다.
- [ ] AC-M1a-6: 변형 3종이 `?variant=a|b|c` 및 디버그 패널로 즉시 전환된다.
- [ ] AC-M1a-7 (성능, **실기기 측정**): `chrome://inspect` 원격 Performance 기록, 5초 연속 드래그 + 10초 카운트다운 구간에서 변형별 p95 프레임 시간 ≤ 20ms, 드롭 프레임 ≤ 5%. React Profiler로 회전 중 커밋 0회. 결과를 `docs/m1a-perf.md`에 변형별로 기록. **판정:** 최소 1개 변형이 기준을 충족하면 M1a 통과; 기준 미달 변형은 실패가 아니라 선택지에서 제외(SVG 변형 전부 미달 시 D1-B 전환 트리거 발동).
- [ ] AC-M1a-8: `npm test`, `npx tsc --noEmit`, `npm run build` 통과.

**M1a 사용자 게이트 (Feel Checklist)** — 실기기에서 사용자가 변형별로 평가:
1. 팔 길이 거리에서 진짜 토마토 타이머처럼 보이는가? (변형 a/b/c 중 선택)
2. 디텐트 딸깍이 손끝(햅틱)과 눈(오버슈트)으로 느껴지는가?
3. 0과 60 경계에서 튐/점프가 없는가?
4. 관성으로 튕겼을 때 자연스럽게 멈추는가?
5. 카운트다운 회전이 매끄러운가?
→ 결정 기록: 선택 변형 + 튜닝 파라미터 JSON을 `src/dial/feelParams.ts` 기본값과 `docs/concept-decision.md`에 반영.
→ **타임박스 소진 시:** 완성된 변형(최소 2종)으로 데모를 진행하고 미완성 변형은 M1b로 이월. 튜닝 패널·관성·드래그 명세는 축소 불가(게이트 핵심).
→ **불합격 폴백:** 어떤 변형도 수용되지 않으면 래스터 비중을 높인 변형(D1-B 강화)으로 1회 추가 반복 후 재게이트. 그래도 실패하면 렌더링 접근 재검토(사용자와 협의).

### M1b — 레이아웃 정밀화 (게이트 통과 후)
1. `layout/fitDial.ts` 일반화: `displayMask` + `obstacles(Circle|RoundedRect)`에 대해 "모든 장애물까지 거리 ≥ r"인 최대 원(거친 그리드 탐색 + 국소 정제), 렌더 풋프린트 여유(margin) 포함. `fitDial.test.ts`(장애물 비교차, 지름 ≥ AC-M1a-2 기준).
2. 자동 감지 `devices/detect.ts`: `screen.width/height × devicePixelRatio`(브라우저 크롬 영향 없음)를 프로필 물리 해상도와 매칭, 허용오차 ±2%, 실패 시 `generic-square`. M1a 디버그 패널의 실측값으로 보정.
3. 프로필 좌표 실측 보정(사용자 기기 스크린샷 대조), `source` 갱신.
4. 프리뷰: 실제 크기(mm) 토글.
- AC: AC-L1(부분), AC-L2, AC-L4.

### M2 — 뽀모도로 사이클 & 상태 표시
1. `domain/pomodoro.ts` — 리듀서 `reduce(state, event, now)`: `idle → running(kind) → done(kind) → wind → running(next)`, `nextKind(completedFocus, interval)`. M1a의 `Session` 형태 재사용.
2. `domain/snap.ts` `magneticSnap(total, targetMinutes, radiusDeg=8)` + `SnapGuide.tsx`. DialController `dragging`에 스냅 훅 주입.
3. `StatusIndicator.tsx` — 모드 라벨 + 세션 점 ●●○○, CoverLayout의 장애물 회피 슬롯.
4. 테스트: `pomodoro.test.ts`, `snap.test.ts`.

### M3 — 소리·진동·설정
1. `audio/audio.ts` — Web Audio, 첫 pointerdown에서 `resume()`, 벨(CC0 확인 샘플 또는 합성), 째깍(기본 off).
2. `platform/haptics.ts` 확장 — 종료 패턴 `[200,100,200]`.
3. `settings/Settings.tsx` — long-press 500ms(드래그 시작과 구분: 이동 < 8px), 스텝퍼 UI.

### M4 — 저장·신뢰성
1. `storage/Storage.ts` 인터페이스 + `storage/localStorageAdapter.ts`(유일 호출 지점, ESLint `no-restricted-globals`로 강제).
2. 영속: `settings`, `timer: Session`, `today {date, completedFocus, lastCountedEndAt}`.
3. 부팅·`visibilitychange` 복원: `now ≥ endAt` → done, `lastCountedEndAt`으로 중복 카운트 방지.
4. `platform/wakeLock.ts` — running 동안 요청, visible 복귀 시 재요청, 미지원 무시. **Secure context 필요 → 실기기 검증은 HTTPS(`@vitejs/plugin-basic-ssl` 또는 터널) 사용.**
5. 날짜 변경 리셋.

### M5 — PWA & 레이아웃 E2E
1. `vite-plugin-pwa` — manifest(`display: fullscreen`, fallback standalone), precache.
2. Playwright `e2e/layout.spec.ts` — 프로필 뷰포트별 렌더 풋프린트 vs 장애물 기하 검사(DOM 측정), 스크린샷 기록; 오프라인 재로드.
3. `docs/device-setup.md` 확장 — 홈 화면 추가 → 커버 화면 PWA 실행 체크리스트.

### M6 — 추가 기믹 & 폴리시
- 완료 시 토마토 흔들림, 기울기 하이라이트(DeviceOrientation 권한, HTTPS 필요) 등 — 각 기믹 추가 후 AC-M1a-7 측정법으로 성능 재검증.

## 5. Spec AC Traceability
| Spec AC | Milestone | Verification |
|---|---|---|
| L1 스크롤 없음·safe zone 비침범 | M1a(수동 배치) → M1b(fitDial) → M5(E2E) | 렌더 풋프린트 경고 / fitDial.test / Playwright |
| L2 다이얼 크기 | M1a → M1b | AC-M1a-2 정의로 측정, fitDial.test |
| L3 상태 표시 배치 | M2 | Playwright 겹침 검사(M5에서 자동화), 수동 |
| L4 프로필 전환·자동 선택 | M1a(URL) → M1b(자동) | detect 단위 테스트 + 실기기 진단값 |
| L5 데스크톱 프리뷰 | M1a(기본) → M1b(mm) | 수동 |
| L6 PWA 전체화면 | M5 | Lighthouse installable, 실기기 |
| T1 사실적 외관 | M1a | Feel Checklist #1 (사용자 게이트) |
| T2 드래그 각도→분 | M1a | dialMath.test |
| T3 디텐트+햅틱 | M1a | dialMath.test + Checklist #2 |
| T4 놓으면 시작·회전 | M1a | 수동 + session.test |
| T5 재잡기/취소 | M1a | DialController.test + 수동 |
| T6 종료 벨·진동·세션 점 | M2(상태) + M3(소리) | pomodoro.test + 수동 |
| T7 휴식 스냅 가이드 | M2 | snap.test, pomodoro.test |
| T8 집중 스냅 가이드 | M2 | 동일 |
| T9 long-press 설정 | M3 | 수동 + 컴포넌트 테스트 |
| T10 째깍/벨 토글 | M3 | 수동 |
| T11 성능 | M1a(기준 수립) → 모든 이후 마일스톤 재측정 | AC-M1a-7 방법 |
| T12 기믹 ≥1 | M1a(관성) → M6(추가) | Checklist #4 |
| R1 Wake Lock | M4 | 실기기 HTTPS 수동 |
| R2 ±1s 복원 | M4 | 가짜 시계 단위 테스트 + 수동 |
| R3 부재 중 완료 | M4 | 단위 테스트(중복 방지 포함) |
| R4 저장소 단일 지점 | M4 | ESLint 규칙 + 리뷰 |
| R5 날짜 리셋 | M4 | 단위 테스트 |
| R6 오프라인 | M5 | Playwright offline |

## 6. Risks & Mitigations
| Risk | Mitigation (trigger) |
|---|---|
| 커버 화면 CSS 뷰포트·카메라 좌표 불확실 | 프로필을 데이터로 분리 + 출처 기록; M1a 디버그 진단값(DPR, screen)으로 실측; M1b에서 보정. 자동 감지 실패 시 `generic-square` |
| SVG 사실감·성능 한계 | 변형 c로 래스터 하이브리드를 M1a에서 실시험; **p95 > 20ms 또는 사용자 거부 시 D1-B 전환** |
| 회전 레이어 비합성(Chrome Android `<g>` transform) | 회전 레이어를 별도 `<svg>`+`will-change:transform` div로 분리, filter 금지 |
| 햅틱 미감지(5ms 짧음, 삼성 모터 특성)/미지원 | 5–30ms 튜닝 슬라이더, 시각 오버슈트를 1차 피드백으로 |
| 커버 화면 브라우저 제스처 간섭 | touch-action/overscroll/contextmenu 명세(M1a-6), AC-M1a-5 |
| 커버 화면 앱 실행 제약 | `docs/device-setup.md`를 M1a부터 제공 |
| 오디오 자동재생 정책 | 첫 pointerdown에서 resume (M3) |
| Secure context 필요 API(Wake Lock, DeviceOrientation) | M4/M6 실기기 검증은 HTTPS dev 서버/터널 |
| M1a 범위 팽창 | ≤2일 타임박스, 비게이트 항목은 M1b로 이동(본 v2에서 반영) |

## 7. Verification Steps
1. 각 마일스톤 종료 시 `npm test && npx tsc --noEmit && npm run build`.
2. M1a: 데스크톱 프리뷰 확인 → 실기기 LAN 접속 → `chrome://inspect` 원격 성능 기록(`docs/m1a-perf.md`) → 사용자 Feel Checklist → `docs/concept-decision.md`.
3. M1b: fitDial/detect 단위 테스트 + 실기기 자동 감지 확인.
4. M4: 가짜 시계 테스트, 새로고침/탭 전환 ±1s 수동 확인(HTTPS).
5. M5: Playwright E2E, Lighthouse PWA installable.
6. 최종: 실기기 커버 화면 PWA 체크리스트 전 항목.

## 8. ADR (final)
- **Decision:** React+TS+Vite; 레이어드 SVG 기반 + 래스터 하이브리드 변형을 M1a에서 병행 시험; Pointer Events + 순수 회전 수학 + 단일 명령형 DialController(유일 transform writer); 2단계 컨셉 마일스톤(M1a 게이트 ≤2일 → M1b 정밀화).
- **Drivers:** 빠른 실물감 판단, 실기기 성능, 네이티브 이식성.
- **Alternatives considered:** 래스터 전용, Canvas 2D, 단일 HTML 목업, Figma 선행, use-gesture, 뷰포트 비율 기반 감지, Rect 기반 safe zone.
- **Why chosen:** 조작감 검증에는 동작하는 코드가 필요하고, 그 코드를 제품에 남기려면 스캐폴드가 합리적. 사실감 불확실성은 변형 c로 게이트 전에 실측.
- **Consequences:** 스캐폴드 비용 소폭; DialController가 중심 복잡도를 가짐(단위 테스트 대상); 프로필 좌표는 실측 보정 필요.
- **Follow-ups:** Capacitor(Preferences, Haptics, Local Notifications by endAt); 프로필 좌표 실측; 변형 결정 후 미선택 변형 코드 제거.

## Changelog
- v3 (iteration 2 approvals + improvements): 상태 전이 전체 명시(`done→dragging` 포함); 드래그 시작 영역을 환형(25–100%)으로, Stem은 시각 요소로 확정(데드존 모순 해소); 하드스톱 re-anchor 슬립 규칙; 재잡기 4px 이후 스냅; touch-action 범위를 다이얼/앱 표면으로 한정(디버그 패널 스크롤 유지); 변형 c 베이크 해상도 = 컨테이너×DPR + 리사이즈 재베이크; DialController 상태 전이 단위 테스트 추가; AC-M1a-2를 게이트 확인 대상으로 하고 비침범 우선 규칙 명시; AC-M1a-7 판정 규칙(변형 제외 vs D1-B 트리거) 명시; 타임박스 소진 시 처리 규칙.
- v2 (iteration 1 feedback): M1 → M1a(게이트, ≤2일)/M1b 분리; DialController 단일 writer + 상태 정의; 누적 각도 하드스톱 & 회전 방향 명시; domain 순수화(ticker 분리), Session 형태 선확정; safe zone 모델을 displayMask+obstacles(Circle|RoundedRect)로 교체, AC-L2 재정의; 자동 감지는 screen×DPR 기반으로 M1b 이동, 오버라이드는 URL/sessionStorage; CoverLayout 컨테이너 기준 크기; 회전 레이어 합성 경로 명시; haptics 래퍼; 조작감 튜닝 슬라이더 + JSON 기록 + Feel Checklist; 렌더 풋프린트 검사; 실기기 원격 성능 측정(p95/드롭률) + D1-B 전환 트리거; device-setup 문서를 M1a로; 제스처 간섭 명세; 변형 3종을 실질적으로 다른 접근으로(c=래스터 하이브리드); 관성을 M1a 유일 기믹으로; AC 추적표; P1↔Driver1 긴장 명시 및 D2-B 기각 사유 정정; HTTPS 필요 API 명시.
