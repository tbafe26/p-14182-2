# p-14182-2 — 스프링부트 인증·인가

글/댓글 REST API에 회원을 붙이고, 요청한 사람이 누구인지 확인(인증)하고 그 사람이 할 수 있는 일인지 확인(인가)하는 방법을 단계별로 익히는 학습용 저장소입니다.

- 모든 커밋에는 `001`, `002` … 처럼 **순번 태그**가 붙어 있습니다.
- 커밋 메세지에는 **무엇을 / 왜 / 확인** 이 적혀 있습니다.
- 단계별 상세 기록은 파트별 문서에 있습니다.

## 목차
- [학습 흐름](#학습-흐름)
- [기술 스택과 실행 방법](#기술-스택과-실행-방법)
- [커밋 따라가는 방법](#커밋-따라가는-방법)
- [인증 방법 (현재)](#인증-방법-현재)
- [문제 추적](#문제-추적)

## 학습 흐름

| 파트 | 태그 | 무엇을 만드나 | 핵심 개념 | 상세 |
|---|---|---|---|---|
| 준비 | 001 | 저장소 준비 | 학습 기록의 틀 | - |
| 1부 | 002 ~ 018 | 회원, 작성자, 인증 정보(username/password → apiKey) | 사칭, 401, `ServiceException`, apiKey | [1부 문서](docs/part1-api-key.md) |

## 기술 스택과 실행 방법

| 구분 | 내용 |
|---|---|
| 언어 / 빌드 | Java 25, Gradle (Kotlin DSL, 래퍼 포함) |
| 프레임워크 | Spring Boot 4.2.0, Spring Web MVC |
| 편의 도구 | Lombok, Spring Boot DevTools |
| 데이터 | Spring Data JPA, H2 (개발용 파일 DB / 테스트용 메모리 DB), H2 콘솔 |
| 검증 | Bean Validation |
| 테스트 | JUnit 5, MockMvc |
| API 문서 | SpringDoc OpenAPI 3.2.0 (Swagger UI) |

실행:
```bash
./gradlew bootRun    # 서버 실행 (기본 포트 8080, dev 프로파일, 샘플 데이터 자동 생성)
./gradlew test       # 테스트 실행 (test 프로파일, 메모리 DB)
```

| 주소 | 설명 |
|---|---|
| http://localhost:8080/swagger-ui/index.html | API 문서 (Swagger UI) |
| http://localhost:8080/h2-console | H2 콘솔 (개발 DB) |

## 커밋 따라가는 방법

- **변경 내용(diff)** : `https://github.com/tbafe26/p-14182-2/commit/태그` — 커밋 메세지와 바뀐 코드를 함께 봅니다.
- **그 시점의 코드** : `https://github.com/tbafe26/p-14182-2/tree/태그` — 그 단계의 문서와 코드 전체를 봅니다.
- **내 PC에서** :
  ```bash
  git clone https://github.com/tbafe26/p-14182-2.git
  cd p-14182-2
  git checkout 010      # 010 단계 코드로 이동
  git checkout main     # 최신으로 복귀
  ```
- 표시
  - **[실험]** : 일부러 문제가 드러나는 상태를 남긴 커밋입니다. 바로 다음 커밋에서 해결합니다.
  - 🔴 Red : 실패하는 테스트를 먼저 작성한 커밋
  - 🟢 Green : 테스트를 통과하도록 구현한 커밋
  - 🔵 Refactor : 동작은 그대로 두고 구조를 다듬은 커밋

## 인증 방법 (현재)

지금은 **글 작성**만 인증이 필요합니다. 요청 주소에 `?apiKey=회원의apiKey` 를 붙입니다.

```bash
curl -X POST "http://localhost:8080/api/v1/posts?apiKey=회원의apiKey"   -H "Content-Type: application/json"   -d '{"title": "제목", "content": "내용"}'
```

- 샘플 회원: `system`, `admin`, `user1`, `user2`, `user3` (비밀번호 모두 `1234`)
- apiKey 는 회원을 만들 때 UUID 로 생성됩니다. H2 콘솔에서 `SELECT username, api_key FROM member` 로 확인할 수 있습니다.

| 상황 | 응답 |
|---|---|
| apiKey 없음 | 400 `400-1` `apiKey-NotBlank-must not be blank` |
| 존재하지 않는 apiKey | 401 `401-1` `존재하지 않는 apiKey 입니다.` |

## 문제 추적

단계를 거치며 드러난 문제와, 어느 태그에서 해결했는지 정리합니다.

| 문제 | 드러난 곳 | 해결 |
|---|---|---|
| 누구나 다른 회원을 사칭할 수 있다 | [`009`](https://github.com/tbafe26/p-14182-2/commit/009) | [`012`](https://github.com/tbafe26/p-14182-2/commit/012) 비밀번호 확인 → [`016`](https://github.com/tbafe26/p-14182-2/commit/016) apiKey |
| 파라미터 검증 실패가 500 이다 | [`009`](https://github.com/tbafe26/p-14182-2/commit/009) | [`011`](https://github.com/tbafe26/p-14182-2/commit/011) `ConstraintViolationException` 처리 |
| 인증 실패 응답이 제각각이다 (404, 500) | [`012`](https://github.com/tbafe26/p-14182-2/commit/012) | [`014`](https://github.com/tbafe26/p-14182-2/commit/014) `ServiceException` 으로 401 통일 |
| 요청마다 username/password 를 보내야 한다 | [`012`](https://github.com/tbafe26/p-14182-2/commit/012) | [`016`](https://github.com/tbafe26/p-14182-2/commit/016) apiKey 로 대체 |
| 클라이언트가 username/password 를 저장해야 한다 | [`012`](https://github.com/tbafe26/p-14182-2/commit/012) | [`016`](https://github.com/tbafe26/p-14182-2/commit/016) apiKey 만 저장 |
| apiKey 도 유출되면 사칭할 수 있다 | [`016`](https://github.com/tbafe26/p-14182-2/commit/016) | 남음 — 탈취가 어려워진 것은 아니고, 유출 시 피해가 비밀번호보다 작을 뿐 |
| apiKey 는 외워서 쓰기 어렵다 | [`016`](https://github.com/tbafe26/p-14182-2/commit/016) | 남음 — username/password 로 로그인하면 apiKey 를 받는 구조로 개선 예정 |
| 글 수정·삭제, 댓글 작성은 아직 인증이 없다 | [`018`](https://github.com/tbafe26/p-14182-2/commit/018) | 남음 — 인증과 권한 체크(인가) 추가 예정 |
