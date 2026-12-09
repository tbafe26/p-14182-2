# p-14182-2 — 스프링부트 인증·인가

글/댓글 REST API에 회원을 붙이고, 요청한 사람이 누구인지 확인(인증)하고 그 사람이 할 수 있는 일인지 확인(인가)하는 방법을 단계별로 익히는 학습용 저장소입니다.

- 모든 커밋에는 `001`, `002` … 처럼 **순번 태그**가 붙어 있습니다.
- 커밋 메세지에는 **무엇을 / 왜 / 확인** 이 적혀 있습니다.
- 단원별 개념 설명과 커밋별 기록은 파트별 문서에 있습니다.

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
| 1부 | 002 ~ 018 | 글/댓글 API, 회원과 작성자, 요청자 식별, API key | stateless, 사칭, 400 vs 401, `ServiceException`, DTO | [1부. API key 인증](docs/part1-api-key.md) |
| 2부 | 019 ~ 047 | 회원가입·로그인, Authorization header, 쓰기 API 인증·인가, Request Scope, 엔티티의 인가 규칙, 내 정보 API | 409, Bearer, 401 vs 403, Hibernate proxy, scoped proxy | [2부. 로그인과 인가](docs/part2-login-authorization.md) |
| 3부 | 048 ~ 057 | 로그인 시 HttpOnly 쿠키 발급, header·쿠키 둘 다로 인증 | XSS, localStorage vs 쿠키, `Set-Cookie`, HttpOnly, Path | [3부. HttpOnly 쿠키](docs/part3-httponly-cookie.md) |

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

1. 로그인해서 API key 를 받습니다. 응답 body 의 `apiKey` 와 함께 `Set-Cookie: apiKey=...; Path=/; HttpOnly` 쿠키도 내려옵니다.

```bash
curl -X POST "http://localhost:8080/api/v1/members/login" -H "Content-Type: application/json" -d '{"username": "user1", "password": "1234"}'
```

2. 글·댓글의 작성·수정·삭제와 내 정보(`GET /api/v1/members/me`) 요청은 인증이 필요합니다. 브라우저는 `apiKey` 쿠키를 자동으로 보내고, 앱 등 쿠키를 쓰지 않는 클라이언트는 `Authorization: Bearer {API key}` header 를 붙입니다. 둘 다 있으면 header 를 씁니다.

```bash
curl -X POST "http://localhost:8080/api/v1/posts" -H "Authorization: Bearer {API key}" -H "Content-Type: application/json" -d '{"title": "제목", "content": "내용"}'
```

- 샘플 회원: `system`, `admin`, `user1`, `user2`, `user3` (비밀번호 모두 `1234`). 회원가입은 `POST /api/v1/members`.
- 조회(GET)는 인증 없이 됩니다. 수정·삭제는 작성자 본인만 할 수 있습니다.

| 상황 | 응답 |
|---|---|
| Authorization header 도 `apiKey` 쿠키도 없음 | 401 `401-1` `로그인 후 이용해주세요.` |
| `Bearer ` 형식이 아님 | 401 `401-2` `Authorization 헤더가 Bearer 형식이 아닙니다.` |
| 존재하지 않는 API key | 401 `401-3` `API 키가 유효하지 않습니다.` |
| 작성자가 아닌데 수정 | 403 `403-1` `1번 글 수정 권한이 없습니다.` 등 |
| 작성자가 아닌데 삭제 | 403 `403-2` `1번 글 삭제 권한이 없습니다.` 등 |

## 문제 추적

단계를 거치며 드러난 문제와, 어느 태그에서 해결했는지 정리합니다.

| 문제 | 드러난 곳 | 해결 |
|---|---|---|
| 누구나 다른 회원을 사칭할 수 있다 | [`009`](https://github.com/tbafe26/p-14182-2/commit/009) | [`012`](https://github.com/tbafe26/p-14182-2/commit/012) 비밀번호 확인 → [`016`](https://github.com/tbafe26/p-14182-2/commit/016) API key |
| 파라미터 검증 실패가 500 이다 | [`009`](https://github.com/tbafe26/p-14182-2/commit/009) | [`011`](https://github.com/tbafe26/p-14182-2/commit/011) `ConstraintViolationException` 처리 |
| 인증 실패 응답이 제각각이다 (404, 500) | [`012`](https://github.com/tbafe26/p-14182-2/commit/012) | [`014`](https://github.com/tbafe26/p-14182-2/commit/014) `ServiceException` 으로 401 통일 |
| 요청마다 username/password 를 보내야 한다 | [`012`](https://github.com/tbafe26/p-14182-2/commit/012) | [`016`](https://github.com/tbafe26/p-14182-2/commit/016) API key 로 대체 |
| 클라이언트가 username/password 를 저장해야 한다 | [`012`](https://github.com/tbafe26/p-14182-2/commit/012) | [`016`](https://github.com/tbafe26/p-14182-2/commit/016) API key 만 저장 |
| API key 도 유출되면 사칭할 수 있다 | [`016`](https://github.com/tbafe26/p-14182-2/commit/016) | 남음 — 탈취가 어려워진 것은 아니고, 유출 시 피해가 비밀번호보다 작을 뿐 |
| API key 는 외워서 쓰기 어렵다 | [`016`](https://github.com/tbafe26/p-14182-2/commit/016) | [`024`](https://github.com/tbafe26/p-14182-2/commit/024) 로그인하면 API key 를 돌려받음 |
| 글 수정·삭제, 댓글 작성은 아직 인증이 없다 | [`018`](https://github.com/tbafe26/p-14182-2/commit/018) | [`031`](https://github.com/tbafe26/p-14182-2/commit/031) ~ [`036`](https://github.com/tbafe26/p-14182-2/commit/036) 인증과 작성자 확인(인가) 추가 |
| API key 가 URL 에 드러난다 | [`016`](https://github.com/tbafe26/p-14182-2/commit/016) | [`027`](https://github.com/tbafe26/p-14182-2/commit/027) `Authorization: Bearer` header 로 전달 |
| 다른 Persistence Context 의 엔티티와 proxy 를 비교하면 `equals` 가 틀린다 | [`031`](https://github.com/tbafe26/p-14182-2/commit/031) | [`031`](https://github.com/tbafe26/p-14182-2/commit/031) proxy 의 실제 클래스와 id 로 비교 |
| header 누락이 400 이고 인증 실패 이유가 구분되지 않는다 | [`029`](https://github.com/tbafe26/p-14182-2/commit/029) | [`039`](https://github.com/tbafe26/p-14182-2/commit/039) 401-1 / 401-2 / 401-3 으로 구분 |
| 컨트롤러마다 인증 코드가 반복된다 | [`036`](https://github.com/tbafe26/p-14182-2/commit/036) | [`039`](https://github.com/tbafe26/p-14182-2/commit/039) `rq.getActor()` 로 모음 |
| 인가 규칙이 컨트롤러 4군데에 흩어져 있다 | [`036`](https://github.com/tbafe26/p-14182-2/commit/036) | [`043`](https://github.com/tbafe26/p-14182-2/commit/043) `Post`·`PostComment` 의 `checkActorCanModify` / `checkActorCanDelete` 로 옮김 |
| 수정·삭제 권한 실패가 같은 코드(403-1)다 | [`033`](https://github.com/tbafe26/p-14182-2/commit/033) | [`045`](https://github.com/tbafe26/p-14182-2/commit/045) 삭제는 403-2 |
| API key 를 localStorage 에 두면 XSS 스크립트가 읽어 간다 | [`024`](https://github.com/tbafe26/p-14182-2/commit/024) | [`052`](https://github.com/tbafe26/p-14182-2/commit/052) HttpOnly 쿠키로 발급 — 단, 응답 body 의 `apiKey` 를 저장하지 않아야 함 |
| 쿠키만 보낸 요청은 인증되지 않는다 | [`049`](https://github.com/tbafe26/p-14182-2/commit/049) | [`054`](https://github.com/tbafe26/p-14182-2/commit/054) header 가 없으면 쿠키에서 API key 를 찾음 |
| 인증이 필요한 메서드마다 `rq.getActor()` 를 직접 불러야 한다 | [`039`](https://github.com/tbafe26/p-14182-2/commit/039) | 남음 — 빠뜨리면 그 API 는 인증 없이 열린다 |
| 비밀번호를 평문으로 저장·비교한다 | [`024`](https://github.com/tbafe26/p-14182-2/commit/024) | 남음 |
| API key 가 만료되지 않는다 | [`016`](https://github.com/tbafe26/p-14182-2/commit/016) | 남음 — 유출되면 계속 쓸 수 있다 |
| 동시 가입 시 unique 제약 위반이 500 으로 나간다 | [`022`](https://github.com/tbafe26/p-14182-2/commit/022) | 남음 — `DataIntegrityViolationException` 처리 없음 |
| 쿠키 인증은 CSRF 에 노출된다 | [`054`](https://github.com/tbafe26/p-14182-2/commit/054) | 남음 — `SameSite` 를 지정하지 않음 |
| 쿠키에 `Secure` 속성과 만료가 없다 | [`052`](https://github.com/tbafe26/p-14182-2/commit/052) | 남음 — HTTP 에도 실리고, 브라우저를 닫으면 사라짐 |
| 로그아웃(쿠키 삭제)이 없다 | [`049`](https://github.com/tbafe26/p-14182-2/commit/049) | 남음 |
