# SpringBootBoard 프로젝트 점검 결과

게시판의 보안 설정, 질문·답변 화면, 데이터 변경 흐름을 검토했습니다. 기능과 설계 항목 4건은 개선과 회귀 테스트 검증을 마쳤으며, 저장형 XSS와 GET 요청에 의한 데이터 변경 등 보안과 운영 항목의 조치 및 공개 배포 시 HTTPS 적용 여부 확인이 남아 있습니다.

## 보안과 운영

| 우선순위 | 점검 사항 | 근거 |
| --- | --- | --- |
| 높음 | **질문·답변 본문의 저장형 XSS.** Markdown 렌더러가 원시 HTML을 통과시키고 상세 화면이 변환 결과를 `th:utext`로 출력합니다. 다른 사용자가 게시글을 열 때 저장된 콘텐츠가 해당 사용자의 브라우저에서 실행될 수 있습니다. | [Markdown 변환](../board/src/main/java/com/board/CommonUtil.java#L20), [질문 출력](../board/src/main/resources/templates/question_detail.html#L9), [답변 출력](../board/src/main/resources/templates/question_detail.html#L59) |
| 높음 | **GET 요청으로 상태 변경.** 답변 삭제, 질문·답변 추천, 로그아웃이 GET으로 동작합니다. Spring Security의 기본 CSRF 검사는 GET 요청을 보호 대상에서 제외합니다. | [답변 삭제·추천](../board/src/main/java/com/board/answer/AnswerController.java#L90), [질문 추천](../board/src/main/java/com/board/question/QuestionController.java#L239), [로그아웃 설정](../board/src/main/java/com/board/SecurityConfig.java#L39) |
| 높음 · 공개 배포 시 | **HTTP로 로그인 정보 전송 가능.** 배포 가이드는 공개 IP의 HTTP 주소를 안내합니다. 가이드대로 HTTP로 접속하면 비밀번호와 세션 정보가 TLS로 보호되지 않습니다. 실제 배포 환경에 HTTPS가 적용됐는지는 별도 확인이 필요합니다. | [GCP 배포 가이드](gcp-vm-deployment-guide.md#L195) |
| 중간 | **사용자명으로 관리자 권한 결정.** 공개 회원가입에서 관리자에게 부여하는 사용자명을 별도로 예약하지 않습니다. 해당 이름이 비어 있으면 일반 가입자가 관리자 역할을 받을 수 있습니다. 현재 코드에는 이 역할로 접근을 제한하는 기능이 확인되지 않았습니다. | [회원가입 입력 제약](../board/src/main/java/com/board/user/UserCreateForm.java#L17), [로그인 권한 부여](../board/src/main/java/com/board/user/UserSecurityService.java#L33) |
| 중간 | **개발용 H2 기본 설정과 로컬 DB 파일 관리.** 기본 설정에서 콘솔이 활성화되고 DB 비밀번호가 비어 있습니다. H2는 기본적으로 콘솔 접속을 로컬로 제한하며 배포 가이드는 콘솔을 끄는 실행 옵션을 안내합니다. `board/local.mv.db`와 `board/local.trace.db`는 Git 추적 대상이어서 로컬 데이터나 진단 로그가 커밋에 포함될 수 있습니다. | [H2 설정](../board/src/main/resources/application.properties#L5), [배포 시 콘솔 비활성화](gcp-vm-deployment-guide.md#L188) |

## 기능과 설계

| 상태 | 점검 사항 | 근거 |
| --- | --- | --- |
| 완료 | **질문 목록 페이지 이동 및 페이지 값 보정.** 페이지 이동 버튼이 숫자 `data-page`를 제출하고 비활성 버튼 클릭을 막도록 수정했습니다. 숫자가 아니거나 음수인 `page` 값은 컨트롤러와 서비스에서 `0`으로 보정합니다. | [페이지 이동 템플릿](../board/src/main/resources/templates/question_list.html#L41), [목록 요청 처리](../board/src/main/java/com/board/question/QuestionController.java#L45), [페이지 요청 생성](../board/src/main/java/com/board/question/QuestionService.java#L111) |
| 완료 | **질문 수정 버튼 복원과 POST 삭제 단일화.** 상세 화면의 질문 `수정` 링크를 복원하고, GET을 보내던 중복 삭제 링크를 제거해 작성자에게 수정 링크와 POST 삭제 폼 하나만 표시합니다. | [상세 화면 버튼](../board/src/main/resources/templates/question_detail.html#L38), [질문 삭제 요청 처리](../board/src/main/java/com/board/question/QuestionController.java#L197) |
| 완료 | **수정 화면 버전 비교로 덮어쓰기 방지.** 질문에 `version` 컬럼과 폼 숨은 필드를 추가해 수정 저장 시 잠금 조회한 최신 버전과 비교합니다. 버전이 다르면 HTTP 409와 충돌 안내 및 최신 내용 다시 불러오기 링크를 표시하고 앞선 저장을 보존합니다. | [질문 수정 폼](../board/src/main/java/com/board/question/QuestionForm.java#L19), [수정 시 잠금과 버전 비교](../board/src/main/java/com/board/question/QuestionService.java#L154) |
| 완료 | **기본 목록 검색 조인 제거와 답변 개수 일괄 집계.** 검색어가 비어 있으면 `Specification` 검색 조인과 `distinct`를 생략하고 `@EntityGraph(attributePaths = "author")`로 작성자를 함께 조회합니다. 현재 페이지 질문의 답변 개수는 `GROUP BY` 쿼리 한 번으로 집계해 목록에 표시합니다. | [답변 개수 집계](../board/src/main/java/com/board/answer/AnswerRepository.java#L14), [목록 조회와 일괄 집계](../board/src/main/java/com/board/question/QuestionService.java#L111), [목록의 답변 개수](../board/src/main/resources/templates/question_list.html#L28) |

## 조치 및 검증 체크리스트

체크박스는 조치와 결과 확인을 모두 마쳤을 때 표시합니다.

- [ ] 질문과 답변에서 허용된 Markdown 서식은 유지하고 원시 HTML과 허용되지 않은 링크 스킴은 차단한다.
- [ ] 답변 삭제, 질문·답변 추천, 로그아웃을 CSRF 보호가 적용되는 POST로 전환하고 GET 요청으로 상태가 바뀌지 않는지 확인한다.
- [ ] 공개 배포에서 HTTP 접속을 HTTPS로 전환하고 로그인 폼과 인증 요청이 HTTPS에서만 처리되는지 확인한다.
- [ ] 관리자 권한을 명시적으로 부여하도록 변경하고 공개 회원가입으로는 관리자 권한을 받을 수 없는지 확인한다.
- [ ] 운영 설정에서 H2 콘솔을 끄고, 로컬 DB와 진단 로그가 커밋에 포함되지 않도록 관리한다.
- [x] 목록에서 이전·다음·번호 이동과 검색어 유지가 동작하며, 잘못된 페이지 값은 내부 오류 없이 처리되는지 확인한다.
- [x] 질문 작성자에게 수정 버튼과 POST 삭제 버튼 하나가 표시되고, 작성자가 아닌 사용자의 변경 요청이 거절되는지 확인한다.
- [x] 두 탭에서 같은 질문을 편집했을 때 오래된 입력에 충돌을 표시하고 앞선 저장 내용을 보존한다.
- [x] 기본 목록에서는 불필요한 검색 조인을 줄이고, 답변 개수를 표시할 때 질문마다 별도 조회가 발생하는지 SQL 로그로 확인한다.
- [x] 페이지 이동, 질문 수정·삭제 버튼, 보안 필터가 적용된 변경 요청을 검증하는 웹 회귀 테스트를 추가한다.

`gradle test --rerun-tasks` 재실행 기준 전체 테스트 54개가 통과했습니다. [QuestionWebRegressionTest.java](../board/src/test/java/com/board/question/QuestionWebRegressionTest.java)에서 Spring Security 필터를 적용한 상태로 3페이지 이전·다음·번호 이동과 검색어 유지, 잘못된 페이지 값 처리, 질문 수정·삭제 버튼 및 등록·수정·삭제 권한/CSRF 거절, 두 탭 수정 충돌과 재시도 차단, 기본 목록 SQL(목록 조회 1회 + 전체 건수 1회 + 답변 개수 `GROUP BY` 1회, 검색 조인·`distinct`·N+1 없음)과 답변 개수 배지 출력을 검증했습니다.

## 개정이력

- `2026-12-03 17:30:07` KST — 프로젝트 점검 결과와 조치 및 검증 체크리스트를 작성했습니다.
- `2026-12-03 17:44:17` KST — 기능과 설계 4건과 웹 회귀 테스트를 개선·검증하고 해당 체크리스트 항목을 완료 표시했습니다.
- `2026-12-03 17:52:13` KST — 목록 답변 개수 배지 렌더링 조건을 수정해 회귀 테스트와 SQL 로그를 재검증하고, 본문 설명과 코드 줄 번호 링크를 현재 구현 기준으로 갱신했습니다.
