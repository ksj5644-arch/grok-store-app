# 매장 운영 앱

두 매장 카페 운영을 위한 점주 Android·iOS 앱, 직원 Android 앱, Firestore 규칙입니다. 모든 설정과 자료는 가짜 예시입니다. 배포·서명·실제 계정 연결은 포함하지 않습니다.

## 구성

- `android/owner` 점주·매니저 앱
- `android/staff` 직원 앱
- `ios/owner` 점주 SwiftUI 소스
- `firebase` 규칙과 에뮬레이터 테스트
- `docs/ANALYSIS.md` 베이스 분석
- `docs/CHANGES.md` 개선 내용과 남은 작업
- `legacy` 이전 iOS 프로젝트

## 확인

```bash
cd android
./gradlew :domain:test :owner:assembleDevDebug :staff:assembleDevDebug
```

```bash
cd firebase
npm install
npx firebase-tools emulators:exec --only firestore --project demo-cheong-rules "npm test"
```

iOS는 Mac의 Xcode에서 `ios/owner/README.md`를 따라 프로젝트를 만듭니다.
