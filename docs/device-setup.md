# 실기기(Z Flip 커버 화면) 접속 가이드 — M1a

M1a 단계는 PWA 설치 없이 **같은 Wi-Fi의 개발 서버에 커버 화면 브라우저로 접속**해서 확인합니다.

## 1. PC에서 개발 서버 실행

```bash
npm install
npm run dev
```

터미널에 출력되는 `Network:` 주소를 확인합니다(예: `http://192.168.0.12:5173/`).
> 5173 포트를 다른 프로젝트가 쓰고 있으면 Vite가 자동으로 5174 등 다음 포트를 씁니다. 항상 터미널에 찍힌 주소를 사용하세요.

PC와 폰이 **같은 Wi-Fi**에 있어야 합니다. 접속이 안 되면 macOS 방화벽에서 node 수신 연결을 허용하세요.

## 2. 커버 화면에서 브라우저 허용 (최초 1회)

1. Galaxy Store에서 **Good Lock** 설치 → **MultiStar** 모듈 설치
2. MultiStar → **"I ♡ Galaxy Foldable" → "커버 화면에서 앱 실행"(Launcher Widget / Cover screen apps)**
3. 목록에서 **Chrome**(또는 삼성 인터넷)을 허용
4. 커버 화면 위젯/런처에 Chrome을 추가

> One UI 버전에 따라 메뉴 이름이 조금 다를 수 있습니다.

## 3. 접속 URL

폰을 접은 상태에서 커버 화면의 Chrome으로 다음 주소를 엽니다.

| 기기 | URL |
|---|---|
| Z Flip7 | `http://<PC-IP>:<port>/?device=flip7&debug=1` |
| Z Flip6 | `http://<PC-IP>:<port>/?device=flip6&debug=1` |

쿼리 파라미터:

| 파라미터 | 값 | 의미 |
|---|---|---|
| `device` | `flip7` \| `flip6` \| `generic` | 기기 프로필(카메라 회피 영역). M1a는 자동 감지 없음 |
| `layout` | `hcenter` (기본) \| `center` \| `clip` \| `max` | 배치 비교: 가로 중앙+살짝 위 / 정중앙+카메라 회피 / 정중앙+잘림 허용 / 최대 크기 |
| `debug` | `1` | 우측 상단 ⚙ 버튼으로 튜닝 패널 열기 |
| `frame` | `0` \| `1` | 기기 프레임 미리보기 강제 끄기/켜기(폰에서는 기본 꺼짐) |

## 4. 디버그 패널에서 확인할 것

- **기기 진단**: `inner`, `screen`, `dpr`, `screen x dpr` 값을 기록해 주세요 → M1b 자동 감지·프로필 보정에 사용합니다.
- **Safe-zone 오버레이**: 켜면 추정한 카메라 영역이 붉게 표시됩니다. 실제 렌즈 위치와 어긋나면 사진을 찍어 공유해 주세요.
- **조작감 슬라이더**: 디텐트 강도, 오버슈트, 햅틱(5–60ms, 기본 25ms), 관성 마찰, 드래그 비율을 실시간 조정 → **JSON 복사**로 결과 저장
  - 일반 HTTP(LAN) 접속에서는 클립보드 API가 막혀 있어 JSON이 텍스트 상자로 표시됩니다. 길게 눌러 복사하세요.
- 주소창이 있는 상태에서도 레이아웃은 아래쪽(카메라 쪽)에 맞춰 정렬됩니다.

## 5. 원격 성능 측정 (AC-M1a-7)

1. 폰: 설정 → 휴대전화 정보 → 소프트웨어 정보 → 빌드번호 7회 탭 → 개발자 옵션 → **USB 디버깅** 켜기
2. USB로 PC에 연결, PC Chrome에서 `chrome://inspect/#devices` 접속 → 폰 Chrome의 탭 **inspect**
3. **Performance** 탭 → 기록 시작 → 5초 연속 드래그 → 놓고 10초 카운트다운 → 기록 중지
4. Frames 트랙에서 **p95 프레임 시간**, **드롭 프레임 비율**을 확인해 `docs/m1a-perf.md`에 변형별로 기록
5. React 커밋 0회 확인: PC의 React DevTools Profiler(원격 inspect 창에서도 동작) 또는 Performance의 Main 트랙에서 회전 중 React 작업이 없는지 확인
