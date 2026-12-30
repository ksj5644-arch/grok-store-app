# iOS 점주 앱 소스

SwiftUI, iOS 16 이상. 이 폴더에는 Xcode 프로젝트 파일이 없습니다. 기존 `CheongOwner` 프로젝트는 `legacy/`로 옮겼습니다.

## Xcode 프로젝트 만들기

1. Xcode에서 iOS App 프로젝트를 만듭니다. 이름 `CheongOwnerNext`, Interface SwiftUI, Language Swift, iOS 16.
2. 생성된 기본 `ContentView.swift`와 앱 파일을 지우고 이 폴더의 `.swift` 파일을 모두 추가합니다.
3. Bundle ID는 예시로 `invalid.cheong.owner`를 씁니다. 서명·팀·실제 Bundle ID는 다음 작업에서 정합니다.
4. Firebase를 붙일 때는 Swift Package로 Firebase Auth, Firestore, Messaging, App Check만 추가합니다. `GoogleService-Info.plist`는 저장소에 넣지 않습니다.
5. 지금은 `SampleStore`의 가짜 자료로 화면을 확인합니다. `FirebasePlaceholders`의 값은 `NO_KEY`, `demo-cheong-dev`입니다.

## 화면

- 오늘: 품절 위험, 미완료 체크, 본사 공지, 근무 공백, 정산 불일치
- 공지 읽음과 체크리스트 완료는 분리
- 장부·정산은 점주만
- 다크 모드에서 배경·글자 대비를 유지
- 알림 딥링크는 `cheong://notice/{store}/{id}` 또는 `cheong://task/{store}/{id}`
- 이미 처리된 항목은 `처리 완료`를 표시

빌드·서명·실기 확인은 이 환경에서 하지 않았습니다.
