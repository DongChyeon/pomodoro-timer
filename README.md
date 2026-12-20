# 다이얼 타이머 (Dial Timer)

다이얼을 감아 쓰는 실물감 있는 비주얼 뽀모도로 타이머입니다. 특히 Galaxy Z Flip을 접은 상태의 커버 화면에 최적화되어, 커버 화면 전체를 실물 타이머처럼 쓸 수 있습니다(Flip 전용 앱은 아닙니다). 빨간 원판이 남은 시간을 보여주고, 톱니 노브를 돌리듯 다이얼을 감으면 1분 눈금마다 햅틱이 옵니다.

| 대기 | 실행 중 | 설정 |
|---|---|---|
| <img src="docs/screenshots/android-cover-idle.png" width="240"> | <img src="docs/screenshots/android-cover-running.png" width="240"> | <img src="docs/screenshots/android-settings.png" width="240"> |

## 구조

| 경로 | 내용 |
|---|---|
| `android/` | **메인 앱.** Kotlin + Jetpack Compose (단일 `:app` 모듈) |
| `src/`, `index.html` | 웹 프로토타입 (React + TypeScript + Vite). 디자인·조작감 참고 구현 |
| `docs/` | 기기 접속 가이드, 컨셉 결정 기록, 스크린샷, 초기 스펙·계획(`docs/planning/`) |
| `CLAUDE.md` | Claude Code 세션용 프로젝트 정보 (실측 기기 정보, 결정 사항, 작업 규칙) |

Android 코드 구성 (`android/app/src/main/java/io/github/dongchyeon/dialtimer/`):

- `domain/` — 순수 로직: 다이얼 각도 계산(`DialMath`), 세션(`Session`)
- `dial/` — `DialController`: 감기·관성·하드스톱·디텐트 상태 머신 (다이얼 각도의 유일한 writer)
- `layout/` — 실제 디스플레이 컷아웃을 피하는 다이얼 배치 계산
- `ui/` — Compose Canvas 비주얼 타이머
- `platform/` — 진동 프리미티브 햅틱, Choreographer 프레임 루프
- `settings/` — 설정 화면과 저장(`SettingsStore`)

## Android 앱

### 준비

- Android Studio (최신 안정판) 또는 Android SDK 커맨드라인 도구
- **JDK 21**
- SDK Platform **37** (compileSdk), minSdk 31
- `android/local.properties`는 저장소에 없습니다. Android Studio로 `android/` 폴더를 열면 자동 생성되고, 커맨드라인이라면 직접 만듭니다:
  ```properties
  sdk.dir=/path/to/Android/sdk
  ```

### 빌드와 테스트

```bash
cd android
./gradlew testDebugUnitTest   # 단위 테스트
./gradlew assembleDebug       # APK: app/build/outputs/apk/debug/app-debug.apk
```

### Z Flip 커버 화면에서 실행

폰에서 개발자 옵션 → USB 디버깅을 켜고 연결합니다.

```bash
adb devices                                   # 기기 확인
adb install -r app/build/outputs/apk/debug/app-debug.apk

# 커버 화면(디스플레이 1)에 띄우기 — 폰을 접은 상태에서
adb shell am start -S --display 1 -n io.github.dongchyeon.dialtimer/.MainActivity
```

커버 화면에서 아이콘으로 바로 열려면 굿락 MultiStar에서 커버 화면 앱으로 허용해야 합니다 (이슈 #5).

### 커버 화면 스크린샷 / 진단

```bash
# 커버 화면의 물리 디스플레이 ID (screencap은 "1"이 아니라 이 uniqueId를 받음)
adb shell dumpsys SurfaceFlinger --display-id
adb exec-out screencap -p -d <커버 화면 display id> > cover.png

# 앱 로그: 화면 크기, 컷아웃, 다이얼 배치, 지원 햅틱
adb logcat -s DialTimer

# 진동이 실제로 재생됐는지 (종류·세기)
adb shell dumpsys vibrator_manager | grep io.github.dongchyeon.dialtimer
```

## 웹 프로토타입

```bash
npm install
npm run dev      # http://localhost:5173/?debug=1  (포트가 사용 중이면 터미널에 나온 주소 사용)
npm test
npm run build
npm run lint
```

URL 파라미터: `device=flip7|flip6|generic`, `layout=hcenter|center|clip|max`, `debug=1`, `frame=0|1`.
실기기 브라우저 접속 방법은 `docs/device-setup.md`를 보세요.

> 웹의 기기 프로필은 제품 이미지 기반 추정값이라, Z Flip7 카메라 위치가 실제(오른쪽 아래)와 반대로 되어 있습니다 (이슈 #2에서 보정).

## 로드맵

- [#2](https://github.com/DongChyeon/pomodoro-timer/issues/2) 디스플레이 크기·형태별 반응형 레이아웃
- [#3](https://github.com/DongChyeon/pomodoro-timer/issues/3) 뽀모도로 사이클 (집중/휴식, 스냅 가이드, 세션 표시)
- [#4](https://github.com/DongChyeon/pomodoro-timer/issues/4) 백그라운드 알람과 상태 복원
- [#5](https://github.com/DongChyeon/pomodoro-timer/issues/5) 커버 화면 바로 실행 경로
