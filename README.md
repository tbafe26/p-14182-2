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
| 3부 | 048 ~ 064 | 로그인 시 HttpOnly 쿠키 발급, header·쿠키 둘 다로 인증, 로그아웃, Swagger 인증 | XSS, localStorage vs 쿠키, `Set-Cookie`, HttpOnly, Path, `Max-Age=0`, profile | [3부. HttpOnly 쿠키](docs/part3-httponly-cookie.md) |
| 4부 | 065 ~ 088 | JWT Access Token 발급, DB 조회 없는 인증, 만료된 토큰 재발급 | JWT, 서명과 secret, jjwt, 만료, Refresh Token, claim | [4부. Access Token (JWT)](docs/part4-access-token.md) |
| 5부 | 089 ~ 133 | 관리자 API, Spring Security 도입, 비밀번호 BCrypt, 인증 필터, Security 인가, 테스트 인증, 쿠키 보안, CORS | 403, 입구컷, 필터 체인, CSRF·SameSite, 단방향 해시, 순환 참조, SecurityContext, ROLE_, STATELESS, `@WithUserDetails`, `Secure`, preflight | [5부. 관리자 API 와 Spring Security](docs/part5-spring-security.md) |

## 기술 스택과 실행 방법

| 구분 | 내용 |
|---|---|
| 언어 / 빌드 | Java 25, Gradle (Kotlin DSL, 래퍼 포함) |
| 프레임워크 | Spring Boot 4.2.0, Spring Web MVC |
| 편의 도구 | Lombok, Spring Boot DevTools |
| 데이터 | Spring Data JPA, H2 (개발용 파일 DB / 테스트용 메모리 DB), H2 콘솔 |
| 검증 | Bean Validation |
| 보안 | Spring Security, jjwt 0.13.0 (JWT) |
| 테스트 | JUnit 5, MockMvc, Mockito |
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

1. 로그인해서 API key 와 Access Token(JWT, 20분 만료)을 받습니다. 응답 body 의 `apiKey`, `accessToken` 과 함께 같은 값의 `apiKey`, `accessToken` 쿠키(`Path=/; Secure; HttpOnly; SameSite=Strict`, 1년 유지)도 내려옵니다.

```bash
curl -X POST "http://localhost:8080/api/v1/members/login" -H "Content-Type: application/json" -d '{"username": "user1", "password": "1234"}'
```

2. 글·댓글의 작성·수정·삭제와 내 정보(`GET /api/v1/members/me`) 요청은 인증이 필요합니다. 브라우저는 두 쿠키를 자동으로 보내고, 앱 등 쿠키를 쓰지 않는 클라이언트는 `Authorization: Bearer {API key} {Access Token}` header 를 붙입니다(Access Token 은 생략 가능). header 가 있으면 쿠키는 보지 않습니다.

```bash
curl -X POST "http://localhost:8080/api/v1/posts" -H "Authorization: Bearer {API key} {Access Token}" -H "Content-Type: application/json" -d '{"title": "제목", "content": "내용"}'
```

3. Access Token 이 유효하면 DB 를 보지 않고 토큰 안의 회원 정보로 인증합니다. 없거나 만료·위조됐으면 API key 의 회원으로 인증하고, Access Token 을 보냈었다면 새 토큰을 `accessToken` 쿠키와 `Authorization` 응답 header 로 내려줍니다.
4. 인증은 컨트롤러에 닿기 전에 인증 필터가 요청마다 한 번 합니다. 인증 정보가 틀리면 그 자리에서 401 을 받습니다. 로그인이 필요한 API 인지, 관리자 API 인지는 Spring Security 의 URL 규칙이 판단해 컨트롤러 전에 막습니다.
5. 로그아웃(`DELETE /api/v1/members/logout`)하면 두 쿠키를 지웁니다. 서버의 API key 와 이미 발급한 Access Token 은 그대로 유효합니다.

- 샘플 회원: `system`, `admin`, `user1`, `user2`, `user3` (비밀번호 모두 `1234`, DB 에는 BCrypt 로 저장). 회원가입은 `POST /api/v1/members`.
- 운영(`prod`)이 아닐 때 샘플 회원의 API key 는 username 과 같습니다. `Authorization: Bearer user1` 로 바로 시험할 수 있고, Swagger UI 의 **Authorize** 에 `user1` 을 넣어도 됩니다. 102 이전에 만든 개발 DB(`db_dev`)라면 비밀번호가 평문으로 남아 로그인할 수 없으므로 파일을 지우고 다시 실행합니다.
- 글·댓글 조회(GET)는 인증 없이 됩니다. 수정·삭제는 작성자 본인만 할 수 있습니다.
- 관리자 API(`/api/v1/adm/members`, `/api/v1/adm/members/{id}`, `/api/v1/adm/posts/count`)는 `system`, `admin` 만 쓸 수 있습니다.
- 다른 출처의 화면은 `http://localhost:3000`, `https://cdpn.io` 만 `/api/**` 를 부를 수 있습니다(CORS). `SameSite=Strict` 라 `cdpn.io` 처럼 다른 사이트의 화면에서는 쿠키가 실리지 않으므로 `Authorization` header 를 씁니다.

| 상황 | 응답 |
|---|---|
| Authorization header 도 `apiKey` 쿠키도 없음 | 401 `401-1` `로그인 후 이용해주세요.` |
| `Bearer ` 형식이 아님 | 401 `401-2` `Authorization 헤더가 Bearer 형식이 아닙니다.` |
| Access Token 이 없거나 유효하지 않고, API key 도 존재하지 않음 | 401 `401-3` `API 키가 유효하지 않습니다.` |
| 작성자가 아닌데 수정 | 403 `403-1` `1번 글 수정 권한이 없습니다.` 등 |
| 작성자가 아닌데 삭제 | 403 `403-2` `1번 글 삭제 권한이 없습니다.` 등 |
| 관리자가 아닌데 관리자 API | 403 `403-3` `관리자만 이용할 수 있습니다.` |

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
| 인증이 필요한 메서드마다 `rq.getActor()` 를 직접 불러야 한다 | [`039`](https://github.com/tbafe26/p-14182-2/commit/039) | [`105`](https://github.com/tbafe26/p-14182-2/commit/105) 잘못된 인증 정보는 필터가 거절 → [`116`](https://github.com/tbafe26/p-14182-2/commit/116) 로그인이 필요한 API 는 Security 규칙으로 컨트롤러 전에 401-1 |
| 비밀번호를 평문으로 저장·비교한다 | [`024`](https://github.com/tbafe26/p-14182-2/commit/024) | [`102`](https://github.com/tbafe26/p-14182-2/commit/102) BCrypt 로 저장하고 `matches` 로 비교 |
| API key 가 만료되지 않는다 | [`016`](https://github.com/tbafe26/p-14182-2/commit/016) | 남음 — 유출되면 계속 쓸 수 있다 |
| 동시 가입 시 unique 제약 위반이 500 으로 나간다 | [`022`](https://github.com/tbafe26/p-14182-2/commit/022) | 남음 — `DataIntegrityViolationException` 처리 없음 |
| 쿠키 인증은 CSRF 에 노출된다 | [`054`](https://github.com/tbafe26/p-14182-2/commit/054) | [`130`](https://github.com/tbafe26/p-14182-2/commit/130) `SameSite=Strict` — [`100`](https://github.com/tbafe26/p-14182-2/commit/100) 에서 끈 CSRF 토큰 검사 대신 다른 사이트의 요청에 쿠키를 싣지 않음 |
| 쿠키에 `Secure` 속성과 만료가 없다 | [`052`](https://github.com/tbafe26/p-14182-2/commit/052) | [`130`](https://github.com/tbafe26/p-14182-2/commit/130) `Secure` 와 1년 `Max-Age` |
| 로그아웃(쿠키 삭제)이 없다 | [`049`](https://github.com/tbafe26/p-14182-2/commit/049) | [`062`](https://github.com/tbafe26/p-14182-2/commit/062) 같은 이름·Path 의 쿠키를 `Max-Age=0` 으로 덮어씀 |
| 로그아웃해도 API key·Access Token 은 서버에서 유효하다 | [`062`](https://github.com/tbafe26/p-14182-2/commit/062) | 남음 — 쿠키만 지움 |
| 개발 중 요청마다 UUID API key 를 찾아 복사해야 한다 | [`016`](https://github.com/tbafe26/p-14182-2/commit/016) | [`059`](https://github.com/tbafe26/p-14182-2/commit/059) 샘플 회원 API key 를 username 으로, [`060`](https://github.com/tbafe26/p-14182-2/commit/060) 운영에서는 제외 |
| Swagger UI 에서 header 인증을 시험할 수 없다 | [`027`](https://github.com/tbafe26/p-14182-2/commit/027) | [`063`](https://github.com/tbafe26/p-14182-2/commit/063) `@SecurityScheme` 으로 Authorize 버튼 |
| 인증할 때마다 API key 로 DB 를 조회한다 | [`016`](https://github.com/tbafe26/p-14182-2/commit/016) | [`077`](https://github.com/tbafe26/p-14182-2/commit/077) Access Token 을 먼저 확인 → [`081`](https://github.com/tbafe26/p-14182-2/commit/081) payload 로 회원 객체를 만들어 DB 조회 없이 인증 |
| 만료된 Access Token 을 다시 발급하지 않는다 | [`077`](https://github.com/tbafe26/p-14182-2/commit/077) | [`087`](https://github.com/tbafe26/p-14182-2/commit/087) API key 로 인증하면서 새 토큰 발급 → [`107`](https://github.com/tbafe26/p-14182-2/commit/107) 인증 필터 한곳에서 발급 |
| Access Token 으로 인증하면 응답의 작성자 이름이 비어 있다 | [`081`](https://github.com/tbafe26/p-14182-2/commit/081) | [`083`](https://github.com/tbafe26/p-14182-2/commit/083) 토큰에 `name` claim 추가 |
| 토큰으로 만든 회원으로는 내 정보의 가입일을 알 수 없다 | [`084`](https://github.com/tbafe26/p-14182-2/commit/084) | [`085`](https://github.com/tbafe26/p-14182-2/commit/085) 내 정보는 DB 에서 다시 읽음 |
| 탈퇴·정지한 회원도 토큰이 만료될 때까지 인증된다 | [`081`](https://github.com/tbafe26/p-14182-2/commit/081) | 남음 — 토큰 경로는 DB 를 보지 않음 |
| 관리자 API 를 누구나 쓸 수 있다 | [`090`](https://github.com/tbafe26/p-14182-2/commit/090) | [`096`](https://github.com/tbafe26/p-14182-2/commit/096) `checkAdmin()` 으로 403-3 → [`113`](https://github.com/tbafe26/p-14182-2/commit/113) Security 의 `/api/*/adm/**` 규칙으로 컨트롤러 전에 403-3 |
| 관리자를 아이디(`system`, `admin`)로 정한다 | [`096`](https://github.com/tbafe26/p-14182-2/commit/096) | 남음 — 역할 컬럼이 없음. Security 에는 [`111`](https://github.com/tbafe26/p-14182-2/commit/111) 부터 `ROLE_ADMIN` 으로 알리지만 근거는 아이디 |
| Spring Security 를 넣으면 모든 요청이 막힌다 | [`099`](https://github.com/tbafe26/p-14182-2/commit/099) | [`100`](https://github.com/tbafe26/p-14182-2/commit/100) `SecurityConfig` 로 모두 허용 → [`109`](https://github.com/tbafe26/p-14182-2/commit/109) ~ [`116`](https://github.com/tbafe26/p-14182-2/commit/116) 인증 결과를 Security 에 알리고 관리자·로그인 여부를 URL 규칙으로 판단 |
| 잘못된 인증 정보도 컨트롤러까지 들어온다 | [`039`](https://github.com/tbafe26/p-14182-2/commit/039) | [`105`](https://github.com/tbafe26/p-14182-2/commit/105) 인증 필터가 먼저 확인하고 RsData JSON 으로 거절 |
| 필터와 `Rq` 가 같은 요청을 두 번 인증한다 | [`105`](https://github.com/tbafe26/p-14182-2/commit/105) | [`118`](https://github.com/tbafe26/p-14182-2/commit/118) 필터가 찾은 회원을 요청 범위 `Rq` 에 넣고 `getActor()` 는 꺼내기만 함 |
| Security 가 막을 때 본문 없는 403 이 나간다 | [`113`](https://github.com/tbafe26/p-14182-2/commit/113) | [`113`](https://github.com/tbafe26/p-14182-2/commit/113) entry point(401-1)와 access denied handler(403-3)를 RsData JSON 으로 |
| 인증된 회원을 SecurityContext 와 `Rq` 두 곳에 둔다 | [`118`](https://github.com/tbafe26/p-14182-2/commit/118) | [`120`](https://github.com/tbafe26/p-14182-2/commit/120) `rq.getActor()` 가 SecurityContext 에서 꺼내고 `Rq` 의 필드를 없앰 |
| 막힐 때 JSON 을 쓰는 코드와 공개 API 목록이 필터·`SecurityConfig` 두 곳에 있다 | [`116`](https://github.com/tbafe26/p-14182-2/commit/116) | 일부 — [`122`](https://github.com/tbafe26/p-14182-2/commit/122) JSON 문자열은 `Ut.json.toString` 하나로 만듦. 응답 쓰기와 공개 API 목록은 남음 |
| Security 기본 로그아웃이 `POST /logout` 을 가로채고, 막힌 요청마다 세션을 만든다 | [`124`](https://github.com/tbafe26/p-14182-2/commit/124) | [`125`](https://github.com/tbafe26/p-14182-2/commit/125) 쓰지 않는 기능을 끄고 `STATELESS` |
| 테스트마다 회원을 찾아 인증 header 를 붙인다 | [`116`](https://github.com/tbafe26/p-14182-2/commit/116) | [`127`](https://github.com/tbafe26/p-14182-2/commit/127) `CustomUserDetailsService` → [`128`](https://github.com/tbafe26/p-14182-2/commit/128) `@WithUserDetails` |
| 다른 출처의 preflight(`OPTIONS`)가 401 로 막힌다 | [`131`](https://github.com/tbafe26/p-14182-2/commit/131) | [`132`](https://github.com/tbafe26/p-14182-2/commit/132) CORS 를 Security 에서 처리 |
| JWT secret 이 저장소(`application.yaml`)에 있다 | [`073`](https://github.com/tbafe26/p-14182-2/commit/073) | 남음 — 학습용 |
