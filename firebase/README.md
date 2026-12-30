# Firebase 규칙

이 폴더는 배포용이 아닙니다. 에뮬레이터에서 역할·매장 규칙을 검증합니다.

## 역할

- `owner`: 두 매장 전체, 장부·정산·손익 포함
- `manager`: 배정 매장의 공지, 체크리스트, 근무, 재고. 장부·정산·손익 불가
- `staff`: 배정 매장 열람, 본인 읽음·체크·근무교대 요청·가능시간

역할은 Auth custom claims(`role`, `stores`)에 두고, 계정 상태(`active`/`suspended`/`removed`)는 `users/{uid}`에 둡니다. 클라이언트가 자기 `role`을 바꿀 수 없습니다. 정지·퇴사 시 `users/{uid}.status`를 바꾸면 규칙이 즉시 거부합니다. 푸시 토큰 삭제는 점주·매니저 또는 본인만 가능합니다. 실제 토큰 일괄 삭제와 claims 발급은 Admin SDK 함수가 필요하며 `docs/CHANGES.md`의 남은 작업에 있습니다.

## 에뮬레이터 테스트

```bash
cd firebase
npm install
npx firebase-tools emulators:exec --only firestore --project demo-cheong-rules "npm test"
```

설정값은 모두 `demo-` 프로젝트와 가짜 계정입니다.
