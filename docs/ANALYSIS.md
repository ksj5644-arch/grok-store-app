# 베이스 코드 분석

검토본 `cheongi-code-2026-12-30-2123`의 Android 점주 v12, Android 직원 v8, iOS 점주 단일 파일, 직원 규칙 조각을 기준으로 합니다. 관찰은 코드에 있는 내용이고, 가설은 실행하지 않아 확인하지 못한 추정입니다.

## 저장 후 버전 충돌과 재시도

관찰:
- 점주 `MainActivity.saveCheck`는 `demo_owner_checks/{sha256}`에 `currentDocument.updateTime` 또는 `exists:false`를 붙입니다. 저장 뒤 다시 읽어 `updateTime`과 `checked`를 대조합니다. 실패하면 `checkStateVerified=false`가 되고 버튼이 `저장 미확인 · 새로고침`으로 바뀝니다. 자동 재시도는 없습니다.
- 점주 `saveLedger`는 버전 조건 없이 문서를 덮어씁니다. 저장 후 `OwnerLedger.same`으로 다시 읽지만, 다른 기기가 먼저 저장한 값을 덮을 수 있습니다.
- iOS `OwnerAPI.commit`도 체크리스트에만 `currentDocument`를 넣고, 장부 저장에는 버전 조건이 없습니다. `LedgerPanel.save`는 실패 시 `verified=false`로 입력을 잠급니다.
- 직원 `commitReport`는 `currentDocument`와 저장 후 필드 대조를 합니다. `operationId`로 같은 요청의 재시도를 구분합니다. `ReportFlowTest.timeoutRestart500Retry`는 타임아웃 뒤 같은 operation id를 유지하고, `conflict`는 409에서 재시도 버튼을 숨깁니다.
- 직원 충돌 문구는 `버전 충돌 · 새로고침 필요`입니다. 서버 내용을 보여 주고 다시 고르는 화면은 없습니다.

가설:
- 장부 동시 수정 시 마지막 쓰기가 이깁니다. 재현: 두 기기에서 같은 월·항목을 열고 서로 다른 금액을 저장합니다.
- 체크리스트 충돌 후 사용자가 새로고침하지 않으면 이전 화면 상태가 서버와 어긋난 채로 남습니다.

## 권한 회수 직후 상태

관찰:
- 직원 `validateMember`는 `demo_staff_members/{uid}`의 `active`, `store`, `name`을 읽습니다. 실패하면 `member=false`입니다.
- `async`는 401/403/`SecurityException`이면 `clear()` 후 로그인 화면으로 보냅니다. `ReportFlowTest.revoked`는 저장 시점에 `active=false`이면 쓰기를 보내지 않고 로그인으로 돌립니다.
- 홈에 머무는 동안 멤버십을 주기적으로 다시 읽지는 않습니다. 캡처 허용 경로만 `checkCapture`로 약 3.5초마다 다시 읽습니다.
- 점주 앱은 `OWNER_ID`와 고정되어 있고, 직원 정지와 같은 회수 모델이 없습니다.
- 규칙 조각 `activeStaff()`는 문서의 `active==true`와 `store=='가상A점'`을 봅니다. 역할은 custom claims가 아니라 문서와 고정 UID에 의존합니다.

가설:
- 점주가 `active`를 false로 바꾼 뒤 직원이 화면을 새로고침하거나 저장하기 전까지는 이미 받은 자료가 화면에 남을 수 있습니다.
- 푸시 토큰 문서는 멤버십과 별개라서, 회수 직후에도 서버가 토큰을 지우지 않으면 알림이 갈 수 있습니다.

## 알림 해제 실패

관찰:
- 점주 `revokePush`, 직원 `revokePush`는 먼저 `PushClient.disableLocal`로 기기 알림을 끕니다. 서버 `demo_push_devices/{uid}_{installation}` 삭제가 실패해도 로그아웃은 진행하고 `서버 알림 해제 미확인`을 보여 줍니다.
- iOS 로그아웃은 `try? await api.removePush`로 실패를 삼키고 `signOut()`합니다. 실패 문구가 없습니다.
- `PushClient.disableLocal`의 `deleteToken` 실패는 무시합니다.

가설:
- 서버 삭제가 실패한 기기는 다음 로그인 전까지 이전 사용자 알림을 받을 수 있습니다. 공유 기기에서 더 위험합니다.

## 지점 오선택

관찰:
- 점주 `filterStore`는 빈 문자열이면 두 매장, 아니면 `가상A점`/`가상B점`입니다. 장부 저장 직전에 `filterStore`와 `entry.store`가 다르면 저장을 중단합니다.
- 푸시 `routeStore`는 점주만 매장 extra를 받고, 직원 앱은 `STORE="가상A점"`에 고정입니다.
- 직원 `reload`는 `demo_staff_data/demo_branch_a`의 `store`가 `가상A점`이 아니면 `SecurityException`입니다.
- 규칙 조각의 직원 쓰기는 `가상A점`만 허용합니다. 두 번째 매장 직원 모델이 없습니다.

가설:
- 점주가 매장 필터를 바꾼 뒤 이전 화면의 장부 대화상자가 남아 있으면, 저장 가드가 현재 `filterStore`를 다시 봅니다. 대화상자를 연 시점의 매장과 저장 시점의 필터가 다르면 저장이 조용히 빠질 수 있습니다. `editLedger`의 확인 콜백이 `filterStore`를 검사합니다.

## 화면 확대·접힘·태블릿

관찰:
- `AppSurface.columns`는 너비와 `fontScale`로 1~3열을 고릅니다. `wide`는 650dp 이상입니다.
- 점주·직원 `TabletBaseTest`는 599~840dp, 글자 배율 1.0~2.0, 회전, 340dp 축소를 측정합니다. 버튼 높이 48dp 미만, 가로 넘침, 너비 0 클릭 영역을 실패로 봅니다.
- 매니페스트는 `configChanges`로 회전 시 Activity를 다시 만들지 않고 `onConfigurationChanged`에서 화면을 다시 그립니다.
- iOS `OwnerHome.columns`는 접근성 글자 크기에서 1열, 그 외 최대 3열입니다.
- 접힘 전용 API(`WindowInfoTracker`, folding feature)는 없습니다. 접힘은 너비 변화로만 대응합니다.

가설:
- 접었다 펼 때 `screenWidthDp`가 바뀌면 다시 그려지지만, 펼친 상태에서 입력 중이던 대화상자 값은 유지되지 않을 수 있습니다.

## iOS 이동 경로

관찰:
- `OwnerHome`은 `NavigationStack(path:)`와 `MenuItem` destination을 씁니다. 푸시 `openPushRoute`는 `path=[item]`으로 해당 메뉴만 엽니다.
- `handle`은 category를 메뉴 id로만 바꿉니다. 공지 id나 업무 id는 경로에 없습니다.
- 로그아웃은 `signedIn=false`로 홈을 바꿉니다. `path`를 비우지 않아도 로그인 화면으로 전환됩니다.
- 뒤로 가기는 시스템 NavigationStack에 맡깁니다. Android처럼 홈으로 한 번에 돌아가는 별도 처리는 없습니다.

가설:
- 알림을 누르면 공지 목록까지는 가지만 특정 공지 상세는 열리지 않습니다.
- 이미 읽은 공지 알림을 다시 눌러도 `처리 완료`를 보여 주지 않습니다.

## 그 밖의 구조

관찰:
- 세 앱 모두 한 파일에 UI, 인증, 저장이 모여 있습니다. 점주 `MainActivity.java`와 iOS `ReviewOwnerApp.swift`가 같은 REST 경로를 씁니다.
- 자료는 `demo_owner_data/{module}`의 `content` 문자열을 줄 단위로 파싱합니다. 구조화된 문서가 아닙니다.
- 직원 공지 읽음과 고정은 `SharedPreferences`에만 있습니다. 체크리스트 완료는 서버 `demo_staff_reports`에 있습니다.
- 점주 체크와 공지 읽음은 같은 `demo_owner_checks.checked`를 씁니다.
- 설정 예시는 `NO_KEY`, `demo-disabled`, `.invalid` 호스트입니다.
- 저장소의 레거시 `CheongOwner`는 검토본과 다른 프로젝트·매장 이름을 담고 있습니다. 새 코드는 그 값을 복사하지 않았습니다.

## 수정 후 확인할 테스트

- 같은 문서에 낮은 version으로 저장하면 충돌이 나고, 새로고침 전에는 성공으로 표시되지 않는지
- 직원 `status`를 `suspended`로 바꾼 직후 읽기·쓰기가 거부되는지
- 푸시 문서 삭제가 실패하면 로그아웃은 되더라도 `서버 해제 미확인`이 남는지
- 매장 필터와 저장 대상이 다를 때 장부가 저장되지 않는지
- 글자 배율 1.6과 2.0, 600dp·840dp, 접힘에 해당하는 좁은 폭에서 버튼이 잘리지 않는지
- iOS에서 알림 딥링크가 공지·업무 상세로 가고, 이미 처리된 항목은 `처리 완료`인지
