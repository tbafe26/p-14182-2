# 5부. 관리자 API 와 Spring Security

[← README](../README.md) · [← 4부](part4-access-token.md) · **5부**

관리자만 쓸 수 있는 API 를 만들고, Spring Security 를 들여와 우리 인증 방식에 맞게 길들이기 시작합니다. 비밀번호를 BCrypt 로 저장하고, 인증을 컨트롤러가 아니라 필터에서 먼저 하도록 옮깁니다. 이 문서는 112강(107)까지의 내용이고, 5부는 다음 강의에서 이어집니다.

## 목차

| 단원 | 커밋 | 강의 | 주제 | 핵심 질문 |
|---|---|---|---|---|
| [20](#20-관리자-api) | 089 ~ 098 | 90 ~ 95강 | 관리자 API | 관리자만 쓰게 하려면 어디서 막나 |
| [21](#21-spring-security-도입) | 099 ~ 100 | 96 ~ 103강 | Spring Security 도입 | 넣기만 하면 왜 모든 요청이 막히나 |
| [22](#22-비밀번호-암호화) | 101 ~ 102 | 104강 | 비밀번호 암호화 | 되돌릴 수 없는 값으로 어떻게 비교하나 |
| [23](#23-인증-필터) | 103 ~ 107 | 105 ~ 112강 | 인증 필터 | 컨트롤러에 닿기 전에 어떻게 거절하나 |
| [정리](#지금까지-정리) | 108 | - | 지금까지 정리 | 남은 문제 |

각 단원은 **이 단원의 문제 → 핵심 개념 → 요청 흐름 → 다른 선택지 → 자주 하는 실수 → 커밋 → 복습 질문** 순서로 씁니다.

---

## 20. 관리자 API

### 이 단원의 문제

회원 목록을 보거나 글이 몇 개인지 세는 일은 관리자에게만 필요합니다. 일반 회원 응답(`MemberDto`)에는 로그인 아이디(`username`)를 넣지 않았는데, 관리자에게는 보여 줘야 합니다. 그리고 이 API 들은 관리자가 아니면 쓸 수 없어야 합니다(90 ~ 94강).

### 핵심 개념

**관리자 API 는 `/api/v1/adm` 아래에**

| API | 설명 | 응답 |
|---|---|---|
| `GET /api/v1/adm/members` | 회원 다건조회 | `MemberWithUsernameDto` 목록 |
| `GET /api/v1/adm/members/{id}` | 회원 단건조회 | `MemberWithUsernameDto` |
| `GET /api/v1/adm/posts/count` | 글 통계 | `{"all": 글 수}` |

컨트롤러도 `ApiV1AdmMemberController`, `ApiV1AdmPostController` 로 나눕니다. 주소만 봐도 관리자용인지 알 수 있고, 나중에 "`/adm/` 아래는 관리자만" 같은 규칙을 한 줄로 걸 수 있습니다.

**누구에게 무엇을 보여 주나**

| DTO | 필드 | 받는 사람 |
|---|---|---|
| `MemberDto` | `id`, `createDate`, `modifyDate`, `name` | 누구나 (글 작성자 정보 등) |
| `MemberWithUsernameDto` | 위 + `username` | 본인(내 정보), 관리자 |

로그인 아이디는 비밀번호의 절반입니다. 아무에게나 보여 주지 않습니다.

**조회 응답 간소화 (91강)**

글 다건·단건조회는 처음부터 `RsData` 없이 데이터만 응답했습니다. 내 정보도 그렇게 맞춥니다. 성공한 조회는 상태 코드 200 이 결과를 말해 주므로 `resultCode`, `msg` 로 한 번 더 감쌀 필요가 없습니다. 실패(401, 403, 404)는 지금처럼 `GlobalExceptionHandler` 가 `RsData` 로 응답합니다.

**관리자 판별과 403-3 (93강)**

```java
// Member
public boolean isAdmin() {
    return "system".equals(username) || "admin".equals(username);
}

public void checkAdmin() {
    if (!isAdmin())
        throw new ServiceException("403-3", "관리자만 이용할 수 있습니다.");
}
```

- 아직 역할 컬럼이 없어서 아이디로 정합니다. `username` 은 Access Token 으로 만든 회원 객체에도 있으므로 DB 를 보지 않고 판별할 수 있습니다.
- 403-1(수정 권한), 403-2(삭제 권한)와 구분되게 403-3 을 씁니다.
- 로그인하지 않았으면 `rq.getActor()` 가 먼저 401-1 을 던집니다. "누구인지 모름"은 401, "누구인지 알지만 안 됨"은 403 입니다.

**입구컷 (95강)**

```java
@GetMapping
public List<MemberWithUsernameDto> getItems() {
    rq.getActor().checkAdmin();

    return memberService.findAll() ...;
}
```

권한 확인을 메서드 맨 앞에서 끝내면, 그 아래 코드는 권한을 걱정하지 않고 본래 일만 합니다. 043 의 `checkActorCanModify` 처럼 규칙은 엔티티에 두고 컨트롤러는 부르기만 합니다.

### 요청 흐름 (098 기준)

```http
GET /api/v1/adm/members
Authorization: Bearer user1
```

```http
HTTP/1.1 403
Content-Type: application/json

{"resultCode": "403-3", "msg": "관리자만 이용할 수 있습니다.", "data": null}
```

```http
GET /api/v1/adm/members
Authorization: Bearer admin
```

```http
HTTP/1.1 200
Content-Type: application/json

[{"id": 1, "createDate": "...", "modifyDate": "...", "username": "system", "name": "시스템"}, {"id": 2, ...}]
```

```mermaid
sequenceDiagram
    participant C as Client
    participant AC as ApiV1AdmMemberController
    participant RQ as Rq
    participant M as Member
    participant MS as MemberService
    participant H as GlobalExceptionHandler

    C->>AC: GET /api/v1/adm/members
    AC->>RQ: getActor()
    alt 인증 정보 없음
        RQ-->>H: ServiceException 401-1
        H-->>C: 401 401-1
    end
    RQ-->>AC: actor
    AC->>M: actor.checkAdmin()
    alt system, admin 이 아님
        M-->>H: ServiceException 403-3
        H-->>C: 403 403-3
    end
    AC->>MS: findAll()
    MS-->>AC: members
    AC-->>C: 200 MemberWithUsernameDto 목록
```

### 다른 선택지

| 선택 | 이 프로젝트 | 다른 방식 |
|---|---|---|
| 관리자 판별 | `username` 이 system, admin | `member.role` 컬럼(예: `USER`, `ADMIN`)을 두고 토큰에도 담음 |
| 권한 확인 위치 | 메서드 맨 앞에서 `checkAdmin()` | Spring Security 의 URL 규칙(`/api/*/adm/**` 는 ADMIN 만)이나 `@PreAuthorize` |
| 조회 성공 응답 | 데이터만 | 모든 응답을 `RsData` 로 감쌈 |

### 자주 하는 실수

- 관리자 API 를 하나 더 만들면서 `checkAdmin()` 을 빠뜨리기. 그 API 는 누구나 쓸 수 있게 됩니다. 메서드마다 직접 불러야 하는 구조의 약점입니다.
- `username` 을 일반 `MemberDto` 에 넣기. 글 목록만 봐도 모든 작성자의 로그인 아이디가 드러납니다.
- 로그인하지 않은 요청에 403 을 주기. 인증이 안 된 것이므로 401 입니다. 095 의 t6 이 이를 확인합니다.
- 응답 모양을 바꾸면서 테스트의 `$.data.*` 를 그대로 두기. 091 은 테스트를 먼저 `$.*` 로 바꿔 실패하게 했습니다.

### 커밋

#### 089 🔴 관리자용 회원 다건조회 테스트
**90강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/089) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/089)

```java
List<Member> members = memberService.findAll();

resultActions
        .andExpect(handler().methodName("getItems"))
        .andExpect(jsonPath("$.length()").value(members.size()));

for (int i = 0; i < members.size(); i++) {
    resultActions.andExpect(jsonPath("$[%d].username".formatted(i)).value(members.get(i).getUsername()));
}
```

- 테스트가 컴파일되도록 빈 `ApiV1AdmMemberController` 와 `MemberService.findAll` 을 더했습니다.

**테스트** 매핑된 메서드가 없어 실패합니다. 실패 1개, 전체 47개.

#### 090 🟢 관리자용 회원 다건조회 구현
**90강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/090) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/090)

```java
public record MemberWithUsernameDto(int id, LocalDateTime createDate, LocalDateTime modifyDate, String username, String name) { ... }

@GetMapping
@Transactional(readOnly = true)
public List<MemberWithUsernameDto> getItems() {
    return memberService.findAll()
            .stream()
            .map(MemberWithUsernameDto::new)
            .toList();
}
```

**테스트** 전체 47개 통과. 아직 누구나 부를 수 있습니다.

#### 091 🔴 내 정보 응답을 RsData 없이 회원 정보만, username 포함으로 기대
**91강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/091) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/091)

```java
// 이전
.andExpect(jsonPath("$.resultCode").value("200-1"))
.andExpect(jsonPath("$.data.id").value(actor.getId()))

// 이후
.andExpect(jsonPath("$.id").value(actor.getId()))
.andExpect(jsonPath("$.username").value(actor.getUsername()))
```

**테스트** 내 정보 관련 테스트 9개가 실패합니다. 실패 9개, 전체 47개.

#### 092 🟢 내 정보는 MemberWithUsernameDto 를 그대로 응답
**91강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/092) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/092)

```java
// 이전
public RsData<MemberDto> me() { ... return new RsData<>("200-1", ..., new MemberDto(actor)); }

// 이후
public MemberWithUsernameDto me() { ... return new MemberWithUsernameDto(actor); }
```

**테스트** 전체 47개 통과.

#### 093 🔴 관리자용 회원 단건조회 테스트
**92강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/093) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/093)

```java
get("/api/v1/adm/members/" + member.getId())      // 200, MemberWithUsernameDto
get("/api/v1/adm/members/" + Integer.MAX_VALUE)   // 404-1
```

**테스트** 새 테스트 2개가 실패합니다. 실패 2개, 전체 49개.

#### 094 🟢 관리자용 회원 단건조회 구현
**92강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/094) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/094)

```java
@GetMapping("/{id}")
public MemberWithUsernameDto getItem(@PathVariable int id) {
    Member member = memberService.findById(id).get();

    return new MemberWithUsernameDto(member);
}
```

- 없는 id 는 `get()` 의 `NoSuchElementException` 을 `GlobalExceptionHandler` 가 404-1 로 바꿉니다.

**테스트** 전체 49개 통과.

#### 095 🔴 관리자가 아니면 관리자용 회원 API 를 쓸 수 없는지 테스트
**93강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/095) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/095)

```java
get("/api/v1/adm/members").header("Authorization", "Bearer " + actor.getApiKey())  // user1
...
.andExpect(status().isForbidden())
.andExpect(jsonPath("$.resultCode").value("403-3"))
```

- 기존 관리자 API 테스트는 admin 의 API key 로 요청하도록 바꿨습니다.
- 로그인하지 않으면 401-1 인지도 확인합니다.

**테스트** 새 테스트 3개가 실패합니다. 실패 3개, 전체 52개.

#### 096 🟢 관리자용 회원 API 는 관리자만 쓸 수 있게 함
**93강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/096) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/096)

- `Member.isAdmin()`, `Member.checkAdmin()` 을 더하고, 두 관리자 메서드 맨 앞에서 `rq.getActor().checkAdmin()` 을 부릅니다.

**테스트** 전체 52개 통과.

#### 097 🔴 관리자용 글 통계 테스트
**94강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/097) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/097)

```java
get("/api/v1/adm/posts/count").header("Authorization", "Bearer " + adminApiKey)
...
.andExpect(jsonPath("$.all").value(postService.count()));
```

**테스트** admin 은 200, user1 은 403-3 을 기대하는 테스트 2개가 실패합니다. 실패 2개, 전체 54개.

#### 098 🟢 관리자용 글 통계 구현
**94강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/098) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/098)

```java
public record AdmPostCountResBody(long all) {}

@GetMapping("/count")
public AdmPostCountResBody count() {
    rq.getActor().checkAdmin();

    return new AdmPostCountResBody(postService.count());
}
```

**테스트** 전체 54개 통과.

### 복습 질문

<details>
<summary>로그인하지 않고 <code>GET /api/v1/adm/members</code> 를 부르면 401 인가 403 인가?</summary>

401(401-1)입니다. `rq.getActor()` 가 `checkAdmin()` 보다 먼저 실행되고, 누구인지 모르는 요청이기 때문입니다.
</details>

<details>
<summary>Access Token 으로 인증한 관리자도 DB 조회 없이 관리자로 판별되나?</summary>

됩니다. `isAdmin()` 은 `username` 만 보고, 토큰으로 만든 회원 객체에도 `username` 이 있습니다.
</details>

<details>
<summary>관리자 확인을 메서드 맨 앞에 두면 좋은 점은?</summary>

그 아래 코드는 권한을 신경 쓰지 않고 본래 일만 하면 되고, 권한이 없는 요청은 아무 일도 하기 전에 끝납니다.
</details>

---

## 21. Spring Security 도입

### 이 단원의 문제

인증·인가를 컨트롤러 메서드마다 직접 부르는 구조는 빠뜨리기 쉽습니다. Spring Security 를 쓰면 "이 주소는 관리자만"처럼 설정으로 정하고, 컨트롤러가 실행되기 전에 막을 수 있습니다(99강). 그런데 의존성을 넣기만 하면 모든 요청이 막힙니다(96강). Spring Security 는 우리가 만든 API key·JWT 인증을 모르기 때문입니다.

### 핵심 개념

**필터는 컨트롤러보다 먼저 실행된다 (100강)**

```
요청 → 서블릿 필터들 (Spring Security 필터 체인) → DispatcherServlet → 인터셉터 → 컨트롤러
```

- 필터는 건물 입구의 경비원입니다. 여기서 거절된 요청은 컨트롤러까지 가지 않습니다.
- Spring Security 의 인증·인가는 이 필터 체인에서 일어납니다.

**넣기만 했을 때 (099)**

| 요청 | 결과 | 이유 |
|---|---|---|
| GET | 401 | 모든 요청에 로그인이 필요하다는 기본 설정 |
| POST, PUT, DELETE | 403 | CSRF 토큰이 없음 |

기본 설정은 Spring Security 가 직접 관리하는 로그인(폼 로그인, HTTP Basic)만 압니다. 우리 `Authorization: Bearer ...` 나 `apiKey` 쿠키는 모르는 값이라 로그인하지 않은 요청으로 봅니다(101강).

**우리가 Spring Security 에 맞춘다 (101 ~ 103강)**

타임리프처럼 서버가 화면을 그리는 웹은 Spring Security 의 기본 방식(폼 로그인, 세션)을 그대로 쓰면 됩니다. REST API + JWT 는 인증 정보가 header 와 토큰으로 오므로, 우리 인증 결과를 Spring Security 가 알아듣는 형태로 바꿔 주는 필터를 직접 만들어야 합니다. 그 필터는 Spring Security 가 "인증됐는지" 판단하는 필터(`UsernamePasswordAuthenticationFilter`)보다 앞에 둡니다(102강). 23단원에서 그 자리를 만듭니다.

**SecurityConfig (97강)**

```java
http
        .authorizeHttpRequests(auth -> auth
                .requestMatchers("/favicon.ico").permitAll()
                .requestMatchers("/h2-console/**").permitAll()
                .requestMatchers("/**").permitAll()
                .anyRequest().authenticated()
        )
        .headers(headers -> headers
                .frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin)
        )
        .csrf(AbstractHttpConfigurer::disable);
```

| 설정 | 이유 |
|---|---|
| `/**` permitAll | 인증·인가는 아직 `Rq` 와 엔티티 메서드가 함. Spring Security 는 문만 열어 둠 |
| `frameOptions` sameOrigin | H2 콘솔은 화면을 frame 안에 그림. 기본값(`X-Frame-Options: DENY`)이면 빈 화면 |
| CSRF 끔 | JSON API 이고 앱은 header 로 인증하므로 CSRF 토큰을 주고받을 방법이 없음 |

**CSRF 와 SameSite (98강)**

CSRF 는 사용자가 다른 사이트에 있을 때 그 사이트가 우리 서버로 요청을 보내게 해서, 브라우저가 자동으로 붙이는 쿠키로 인증을 통과하는 공격입니다. 쿠키의 `SameSite` 속성이 어느 요청에 쿠키를 실을지 정합니다.

| SameSite | 다른 사이트에서 온 요청에 쿠키를 싣나 | 보안 |
|---|---|---|
| `None` | 모두 실음 (`Secure` 필수) | 낮음 |
| `Lax` | 링크 이동 같은 GET 만 실음 | 보통 |
| `Strict` | 싣지 않음 | 높음 |

요즘 브라우저는 지정하지 않으면 대부분 `Lax` 로 봅니다. 상태를 바꾸는 요청을 GET 으로 만들지 않고, CORS 로 허용할 출처를 좁게 두면, `Lax` 쿠키와 header 인증은 CSRF 토큰 없이도 대부분 안전합니다. 이 프로젝트는 아직 `SameSite` 를 명시하지 않았습니다.

### 요청 흐름

**099: 의존성만 넣었을 때**

```http
POST /api/v1/posts
Authorization: Bearer user1
Content-Type: application/json

{"title": "제목", "content": "내용"}
```

```http
HTTP/1.1 403
```

```mermaid
sequenceDiagram
    participant C as Client
    participant SF as Spring Security 필터 체인
    participant PC as ApiV1PostController

    C->>SF: POST /api/v1/posts (Bearer user1)
    Note over SF: CSRF 토큰 없음
    SF-->>C: 403
    Note over PC: 실행되지 않음
```

**100: SecurityConfig 이후**

```mermaid
sequenceDiagram
    participant C as Client
    participant SF as Spring Security 필터 체인
    participant PC as ApiV1PostController
    participant RQ as Rq

    C->>SF: POST /api/v1/posts (Bearer user1)
    Note over SF: CSRF 끔, /** permitAll - 통과
    SF->>PC: write()
    PC->>RQ: getActor()
    RQ-->>PC: user1
    PC-->>C: 201
```

### 다른 선택지

| 선택 | 이 프로젝트 | 다른 방식 |
|---|---|---|
| 접근 규칙 | 모두 permitAll (지금은) | `/api/*/adm/**` 는 ADMIN, 쓰기는 authenticated 처럼 URL 규칙 |
| CSRF | 끔 | `CookieCsrfTokenRepository` 로 켜고 클라이언트가 토큰을 header 로 돌려보냄 |
| H2 콘솔 frame | sameOrigin | `frameOptions().disable()`. 다른 사이트가 우리 화면을 frame 에 넣는 클릭재킹을 막지 못함 |

### 자주 하는 실수

- 의존성을 넣고 테스트를 돌려 보지 않기. 099 처럼 54개 중 50개가 한꺼번에 깨집니다.
- 규칙의 순서를 생각하지 않기. 규칙은 위에서부터 처음 맞는 것이 적용되므로, `/**` permitAll 아래의 `anyRequest().authenticated()` 에는 닿는 요청이 없습니다.
- CSRF 를 끄면서 쿠키 인증의 위험을 잊기. 쿠키로 인증하는 한 `SameSite` 를 정하는 일이 남습니다.

### 커밋

#### 099 [실험] Spring Security 의존성만 추가 — 모든 요청이 막힘
**96강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/099) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/099)

```kotlin
implementation("org.springframework.boot:spring-boot-starter-security")
testImplementation("org.springframework.boot:spring-boot-starter-security-test")
```

**테스트** 54개 중 50개 실패. 통과한 4개는 컨트롤러를 거치지 않는 `AuthTokenServiceTest` 입니다. GET 은 401, 쓰기는 403 으로 막혀 handler 가 없습니다.

#### 100 SecurityConfig: 모든 요청 허용, H2 콘솔 frame 허용, CSRF 끔
**97강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/100) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/100)

- 위 핵심 개념의 `SecurityConfig` 를 더했습니다. `SecurityFilterChain` 을 빈으로 등록하면 기본 설정 대신 이 설정이 쓰입니다.

**테스트** 전체 54개 통과. H2 콘솔은 브라우저로 열어 보지 않았습니다.

### 복습 질문

<details>
<summary>Spring Security 를 넣기만 했을 때 GET 은 401, POST 는 403 인 이유는?</summary>

GET 은 로그인이 필요하다는 기본 규칙에 걸리고, POST 는 그보다 먼저 CSRF 토큰 검사에 걸리기 때문입니다.
</details>

<details>
<summary>Spring Security 가 우리 API key 를 알아듣게 하려면 어디에 무엇을 넣어야 하나?</summary>

`UsernamePasswordAuthenticationFilter` 보다 앞에, 우리 인증 정보를 확인하는 필터를 넣어야 합니다.
</details>

<details>
<summary>H2 콘솔이 빈 화면으로 나오는 이유는?</summary>

H2 콘솔은 frame 안에 화면을 그리는데, Spring Security 가 기본으로 `X-Frame-Options: DENY` 를 붙여 frame 을 막기 때문입니다.
</details>

---

## 22. 비밀번호 암호화

### 이 단원의 문제

024 부터 비밀번호를 받은 그대로 DB 에 저장하고 `equals` 로 비교했습니다. DB 가 새거나 누군가 테이블을 열어 보면 모든 회원의 비밀번호가 그대로 보입니다. 같은 비밀번호를 다른 사이트에서도 쓰는 사람이 많으므로 피해가 우리 서비스에서 끝나지 않습니다(104강).

### 핵심 개념

**암호화가 아니라 단방향 해시**

| | 양방향 암호화 | 단방향 해시 (BCrypt) |
|---|---|---|
| 원래 값 복원 | 키가 있으면 가능 | 불가능 |
| 맞는지 확인 | 복호화해서 비교 | 입력값을 같은 방식으로 바꿔 비교 |
| 비밀번호에 | 키가 새면 끝 | 적합 |

**BCrypt 의 성질**

```
$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy
 │   │  └ salt(22자) + 해시(31자)
 │   └ cost: 2^10 번 반복
 └ 알고리즘 버전
```

- 같은 비밀번호라도 encode 할 때마다 salt 가 달라 결과가 다릅니다. 그래서 저장값끼리 `equals` 로 비교할 수 없고, `matches(입력값, 저장값)` 이 저장값 안의 salt 를 꺼내 다시 계산해 비교합니다.
- 일부러 느립니다. 빠른 해시(SHA-256 등)는 초당 수십억 번 대입해 볼 수 있지만, BCrypt 는 cost 를 올려 한 번 계산에 시간이 걸리게 합니다.

**PasswordEncoder**

Spring Security 의 `PasswordEncoder` 인터페이스(`encode`, `matches`)를 빈으로 등록하고 `BCryptPasswordEncoder` 를 씁니다. 비밀번호를 다루는 규칙은 `MemberService` 에 모읍니다.

```java
public Member join(String username, String password, String nickname) {
    ...
    Member member = new Member(username, passwordEncoder.encode(password), nickname);
    ...
}

public void checkPassword(Member member, String rawPassword) {
    if (!passwordEncoder.matches(rawPassword, member.getPassword()))
        throw new ServiceException("401-2", "비밀번호가 일치하지 않습니다.");
}
```

### 요청 흐름 (102 기준)

```http
POST /api/v1/members
Content-Type: application/json

{"username": "usernew", "password": "1234", "nickname": "무명"}
```

```mermaid
sequenceDiagram
    participant C as Client
    participant MC as ApiV1MemberController
    participant MS as MemberService
    participant PE as PasswordEncoder
    participant DB as DB

    C->>MC: 회원가입 (password 1234)
    MC->>MS: join(username, 1234, nickname)
    MS->>PE: encode(1234)
    PE-->>MS: $2a$10$...
    MS->>DB: INSERT member (password = $2a$10$...)
    C->>MC: 로그인 (password 1234)
    MC->>MS: checkPassword(member, 1234)
    MS->>PE: matches(1234, $2a$10$...)
    PE-->>MS: true
    MC-->>C: 200 + apiKey, accessToken
```

### 다른 선택지

| 선택 | 이 프로젝트 | 다른 방식 |
|---|---|---|
| 알고리즘 | BCrypt | Argon2, SCrypt, PBKDF2. 메모리까지 많이 쓰게 해 GPU 대입을 더 어렵게 함 |
| 알고리즘 교체 대비 | `BCryptPasswordEncoder` | `PasswordEncoderFactories.createDelegatingPasswordEncoder()`. `{bcrypt}$2a$...` 처럼 앞에 알고리즘 이름을 붙여, 나중에 바꿔도 옛 값을 확인할 수 있음 |
| 빈 위치 | `AppConfig` (23단원에서 옮김) | 보안 설정 클래스 |

### 자주 하는 실수

- 저장값과 입력값을 `encode` 해서 `equals` 로 비교하기. salt 가 달라 항상 다릅니다.
- `encode` 를 두 번 하기. 컨트롤러와 서비스에서 한 번씩 하면, 해시의 해시가 저장되어 로그인이 영원히 안 됩니다.
- 평문이 들어 있는 예전 데이터를 그대로 두기. 개발 DB(`db_dev`)를 102 이전에 만들었다면 지우고 다시 실행해야 샘플 회원으로 로그인할 수 있습니다.
- 비밀번호를 로그에 남기기. 요청 body 를 통째로 로그에 찍으면 평문이 남습니다.

### 커밋

#### 101 🔴 회원가입하면 비밀번호를 암호화해서 저장하는지 테스트
**104강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/101) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/101)

```java
Member member = memberService.findByUsername("usernew").get();

assertThat(member.getPassword()).isNotEqualTo("1234");
assertThat(passwordEncoder.matches("1234", member.getPassword())).isTrue();
```

- 테스트가 컴파일되도록 `SecurityConfig` 에 `PasswordEncoder` 빈을 더했습니다.

**테스트** 저장값이 `1234` 라 실패합니다. 실패 1개, 전체 55개.

#### 102 🟢 회원가입 때 비밀번호를 BCrypt 로 암호화하고 로그인은 matches 로 비교
**104강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/102) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/102)

```java
// ApiV1MemberController.login
// 이전
if (!member.getPassword().equals(reqBody.password))
    throw new ServiceException("401-2", "비밀번호가 일치하지 않습니다.");

// 이후
memberService.checkPassword(member, reqBody.password);
```

- `join` 이 `passwordEncoder.encode(password)` 를 저장합니다. 샘플 회원도 `join` 으로 만들므로 함께 암호화됩니다.

**테스트** 전체 55개 통과. 샘플 회원 로그인 테스트도 그대로 통과합니다.

### 복습 질문

<details>
<summary>같은 비밀번호 <code>1234</code> 로 가입한 두 회원의 저장값은 같은가?</summary>

다릅니다. encode 할 때마다 salt 가 새로 정해지기 때문입니다.
</details>

<details>
<summary>그러면 로그인할 때 어떻게 맞는지 아나?</summary>

`matches` 가 저장값 안에 들어 있는 salt 와 cost 를 꺼내, 입력값을 같은 조건으로 다시 계산해 비교합니다.
</details>

<details>
<summary>비밀번호 해시에 SHA-256 을 쓰지 않는 이유는?</summary>

너무 빨라서 대입 공격을 막지 못하기 때문입니다. 비밀번호용 해시는 일부러 느리게 만듭니다.
</details>

---

## 23. 인증 필터

### 이 단원의 문제

지금은 컨트롤러가 `rq.getActor()` 를 불러야 인증이 일어납니다. 잘못된 API key 를 보낸 요청도 일단 컨트롤러까지 들어왔다가 거절됩니다. 21단원에서 본 대로, 우리 인증 방식을 Spring Security 에 알려 주려면 컨트롤러보다 앞, `UsernamePasswordAuthenticationFilter` 보다 앞에 우리 필터가 있어야 합니다(105 ~ 112강).

### 핵심 개념

**OncePerRequestFilter 와 `filterChain.doFilter` (105, 107강)**

```java
public class CustomAuthenticationFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        filterChain.doFilter(request, response);
    }
}
```

- `OncePerRequestFilter` 는 한 요청 안에서 한 번만 실행됩니다. `@Component` 로 만든 필터는 서블릿 필터로도 자동 등록되지만, 이 덕분에 두 번 실행되지 않습니다.
- `filterChain.doFilter` 가 다음 필터로, 결국 컨트롤러로 요청을 넘깁니다. 부르지 않으면 요청이 거기서 끝나고 빈 200 응답이 나갑니다(107강 실험).
- 필터가 `response` 에 직접 쓰고 `return` 하면 컨트롤러 없이 응답할 수 있습니다. 107강에서는 `/api/` 요청 전체에 404 와 엉뚱한 메시지를 돌려주는 실험으로 확인합니다.

**로그 레벨 (106강)**

Spring Boot 의 기본 로그 레벨은 INFO 라서 `logger.debug(...)` 가 보이지 않습니다. 개발·테스트에서는 우리 패키지만 DEBUG 로 낮춥니다.

```yaml
logging:
  level:
    com.back: DEBUG
```

**필터가 확인할 요청과 그냥 넘길 요청 (108, 110강)**

| 요청 | 필터 | 이유 |
|---|---|---|
| `/api/` 가 아님 (H2 콘솔, Swagger) | 통과 | API 인증 대상이 아님 |
| 로그인, 로그아웃, `POST /api/v1/members` | 통과 | 예전 쿠키가 남아 있어도 로그인·로그아웃·가입은 되어야 함 |
| 인증 정보가 하나도 없음 | 통과 | 글 목록처럼 로그인 없이 쓰는 API 가 있음. 필요하면 컨트롤러가 401-1 |
| 인증 정보가 있음 | 확인 | 틀리면 컨트롤러까지 가지 않고 401 |

**순환 참조 (109강)**

필터가 `Rq` 를 쓰게 되면서 빈들이 서로를 기다리는 고리가 생깁니다.

```
SecurityConfig → CustomAuthenticationFilter → Rq → MemberService → PasswordEncoder (SecurityConfig 안의 빈)
```

Spring Boot 는 순환 참조를 허용하지 않으므로 애플리케이션이 뜨지 않습니다. `PasswordEncoder` 빈을 `AppConfig` 로 옮겨 고리를 끊습니다.

**필터의 예외는 직접 응답한다 (112강)**

`GlobalExceptionHandler`(`@RestControllerAdvice`)는 컨트롤러에서 던진 예외만 잡습니다. 필터는 그보다 바깥에서 실행되므로, 필터의 `ServiceException` 은 직접 잡아서 같은 모양의 JSON 을 써야 합니다.

```java
try {
    work(request, response, filterChain);
} catch (ServiceException e) {
    RsData<Void> rsData = e.getRsData();

    response.setStatus(rsData.statusCode());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    response.getWriter().write(jsonMapper.writeValueAsString(rsData));
}
```

- 문자열을 직접 이어 붙이지 않고 `RsData` 를 `JsonMapper` 로 직렬화합니다. 메시지에 따옴표가 들어가도 깨지지 않고, `GlobalExceptionHandler` 의 응답과 모양이 같습니다.
- 문자 인코딩을 정하지 않으면 한글 `msg` 가 깨집니다.

**재발급은 필터에서 한 번만 (106 ~ 107)**

19단원의 재발급은 컨트롤러가 `rq.getActor()` 를 불러야만 일어났습니다. 필터는 모든 `/api/` 요청을 지나므로, 재발급을 필터로 옮기면 글 목록만 보는 요청에서도 새 토큰을 받습니다. `Rq.getActor()` 에서는 재발급을 뺍니다. 둘 다 발급하면 `Set-Cookie: accessToken=...` 이 한 응답에 두 번 붙습니다.

### 요청 흐름 (107 기준)

```http
POST /api/v1/posts
Authorization: Bearer 00000000-0000-0000-0000-000000000000
Content-Type: application/json

{"title": "제목", "content": "내용"}
```

```http
HTTP/1.1 401
Content-Type: application/json;charset=UTF-8

{"resultCode": "401-3", "msg": "API 키가 유효하지 않습니다.", "data": null}
```

```mermaid
sequenceDiagram
    participant C as Client
    participant F as CustomAuthenticationFilter
    participant RQ as Rq
    participant PC as ApiV1PostController

    C->>F: POST /api/v1/posts
    alt /api/ 가 아님, 로그인·로그아웃·가입, 인증 정보 없음
        F->>PC: filterChain.doFilter
    else 인증 정보 있음
        F->>RQ: getAuthTokens()
        RQ-->>F: apiKey, accessToken
        F->>RQ: findByAccessToken(accessToken)
        alt 토큰 유효
            RQ-->>F: actor (DB 조회 없음)
        else 토큰 없음, 만료, 위조
            F->>RQ: findByApiKey(apiKey)
            alt 회원 없음
                RQ-->>F: ServiceException 401-3
                F-->>C: 401 RsData JSON (컨트롤러 실행 안 됨)
            else 회원 있음
                RQ-->>F: actor
                Note over F: 토큰을 보냈다면 refreshAccessToken(actor)
            end
        end
        F->>PC: filterChain.doFilter
        PC->>RQ: getActor() - 다시 인증
        PC-->>C: 201
    end
```

마지막 줄처럼 필터가 찾은 회원은 버려지고, 컨트롤러의 `rq.getActor()` 가 같은 일을 한 번 더 합니다. 필터의 결과를 Spring Security 에 맡겨 두고 꺼내 쓰는 것은 다음 단계입니다.

### 다른 선택지

| 선택 | 이 프로젝트 | 다른 방식 |
|---|---|---|
| 필터의 인증 결과 | 확인만 하고 버림 (지금은) | `SecurityContextHolder` 에 `Authentication` 으로 넣고, 이후 필터와 컨트롤러가 꺼내 씀 |
| 필터 예외 응답 | 필터 안에서 직접 JSON 작성 | `AuthenticationEntryPoint` 에 맡기거나, `HandlerExceptionResolver` 로 `GlobalExceptionHandler` 에 넘김 |
| 인증 위치 | 서블릿 필터 | Spring MVC `HandlerInterceptor`. 컨트롤러 직전에 실행되지만 Spring Security 와는 따로 움직임 |
| 건너뛸 요청 | 필터 안의 조건문 | `shouldNotFilter()` 를 재정의 |

### 자주 하는 실수

- `filterChain.doFilter` 다음에 `return` 을 빼먹기. 아래 코드가 이어서 실행되어 다음 필터를 두 번 부릅니다.
- 로그인 요청을 건너뛰지 않기. 잘못된 `apiKey` 쿠키가 남은 브라우저는 401-3 에 막혀 다시 로그인할 수도 없습니다.
- 필터에서 던진 예외가 `@RestControllerAdvice` 로 잡힐 거라 생각하기. 테스트에서는 `perform` 이 예외를 그대로 던지고, 실제 서버에서는 500 으로 나갑니다.
- `response.setContentType("application/json")` 만 쓰기. 문자 인코딩이 ISO-8859-1 이 되어 한글이 `?` 로 나옵니다.
- 필터와 `Rq` 양쪽에서 재발급하기. `Set-Cookie` 가 두 번 붙습니다. 106 의 테스트가 정확히 1개인지 확인합니다.

### 커밋

#### 103 CustomAuthenticationFilter 를 Spring Security 필터 체인에 끼움
**105 ~ 106강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/103) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/103)

```java
// SecurityConfig
.addFilterBefore(customAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

// CustomAuthenticationFilter
logger.debug("Processing request for " + request.getRequestURI());
filterChain.doFilter(request, response);
```

- `application.yaml` 에 `com.back: DEBUG` 를 더했습니다.

**테스트** 전체 55개 통과. 요청 2개를 보내는 `ApiV1AdmPostControllerTest` 에서 로그가 2번 찍혀, 요청당 한 번 실행되는 것을 확인했습니다.

#### 104 🔴 인증 정보가 잘못되면 컨트롤러에 닿기 전에 막히는지 테스트
**111강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/104) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/104)

```java
// 이전
.andExpect(handler().handlerType(ApiV1PostController.class))
.andExpect(handler().methodName("write"))

// 이후 (인증 필터에서 막혀 컨트롤러까지 오지 않는다)
.andExpect(result -> assertThat(result.getHandler()).isNull())
```

**테스트** 글 작성 t11(없는 API key, 401-3)과 t14(Bearer 형식 아님, 401-2)가 실패합니다. 실패 2개, 전체 55개.

#### 105 🟢 인증 필터가 apiKey·accessToken 을 확인하고 틀리면 바로 거절
**108 ~ 112강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/105) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/105)

```java
// Rq: 필터와 getActor() 가 함께 쓰도록 꺼내 둠
public record AuthTokens(String apiKey, String accessToken) { ... }
public AuthTokens getAuthTokens() { ... }
public Optional<Member> findByAccessToken(String accessToken) { ... }
public Member findByApiKey(String apiKey) { ... }  // 없으면 401-3

// CustomAuthenticationFilter.work
Rq.AuthTokens authTokens = rq.getAuthTokens();

if (authTokens.isEmpty()) {
    filterChain.doFilter(request, response);
    return;
}

if (authTokens.apiKey().isBlank())
    throw new ServiceException("401-1", "로그인 후 이용해주세요.");

Member actor = rq.findByAccessToken(authTokens.accessToken())
        .orElseGet(() -> rq.findByApiKey(authTokens.apiKey()));
```

- 위 핵심 개념의 건너뛰기 조건과 예외 응답을 넣었습니다.
- `PasswordEncoder` 빈을 `AppConfig` 로 옮겼습니다. 옮기기 전에는 순환 참조로 55개 모두 실패했습니다.

**테스트** 104 의 실패 2개가 통과해 전체 55개 통과. 필터의 응답 body 가 `GlobalExceptionHandler` 와 같은 모양(`resultCode`, `msg`, `data: null`)인 것도 확인했습니다.

#### 106 🔴 로그인이 필요 없는 API 에서도 쓸 수 없는 accessToken 이면 재발급하는지 테스트
**111강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/106) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/106)

```java
get("/api/v1/posts")
        .cookie(new Cookie("apiKey", actor.getApiKey()), new Cookie("accessToken", "wrong-access-token"))
...
List<String> accessTokenSetCookies = result.getResponse().getHeaders("Set-Cookie")
        .stream()
        .filter(setCookie -> setCookie.startsWith("accessToken="))
        .toList();

assertThat(accessTokenSetCookies).hasSize(1);
```

**테스트** 새 테스트 2개. 글 다건조회는 `Set-Cookie` 가 0개라 실패하고, 글 작성은 지금도 1개라 통과합니다. 실패 1개, 전체 57개.

#### 107 🟢 accessToken 재발급을 인증 필터 한곳으로 옮김
**111강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/107) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/107)

```java
// CustomAuthenticationFilter
Member actor = rq.findByAccessToken(authTokens.accessToken()).orElse(null);

if (actor == null) {
    actor = rq.findByApiKey(authTokens.apiKey());

    if (!authTokens.accessToken().isBlank()) rq.refreshAccessToken(actor);
}

// Rq.getActor
// 이전: apiKey 로 찾은 뒤 토큰을 보냈다면 재발급
// 이후
if (member == null) member = findByApiKey(apiKey);
```

**테스트** 106 의 실패가 통과해 전체 57개 통과. 19단원의 내 정보 재발급 테스트도 그대로 통과합니다.

### 복습 질문

<details>
<summary>인증 정보가 없는 요청을 필터가 그냥 통과시키는 이유는?</summary>

글 목록처럼 로그인 없이 쓰는 API 가 있기 때문입니다. 인증이 필요한 API 라면 컨트롤러의 `rq.getActor()` 가 401-1 을 줍니다.
</details>

<details>
<summary>필터에서 던진 <code>ServiceException</code> 을 <code>GlobalExceptionHandler</code> 가 잡지 못하는 이유는?</summary>

`@RestControllerAdvice` 는 DispatcherServlet 이 컨트롤러를 실행하다 생긴 예외만 처리하는데, 필터는 DispatcherServlet 보다 먼저 실행되기 때문입니다.
</details>

<details>
<summary><code>PasswordEncoder</code> 빈을 <code>AppConfig</code> 로 옮긴 이유는?</summary>

`SecurityConfig` 가 필터를, 필터가 `Rq` 를, `Rq` 가 `MemberService` 를, `MemberService` 가 `SecurityConfig` 안의 `PasswordEncoder` 를 필요로 해서 순환 참조가 생겼기 때문입니다.
</details>

<details>
<summary>지금 구조에서 유효한 Access Token 으로 글을 쓰면 인증은 몇 번 일어나나?</summary>

두 번입니다. 필터에서 한 번, 컨트롤러의 `rq.getActor()` 에서 한 번. 둘 다 서명만 확인하므로 DB 조회는 없습니다.
</details>

---

## 지금까지 정리

**108** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/108) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/108) — 4부 17 ~ 19단원과 5부 문서, README 를 갱신한 커밋입니다. 코드 변경은 없습니다 (테스트 57개 통과).

- 관리자 API 는 `/api/v1/adm` 아래에 두고, 메서드 맨 앞에서 `checkAdmin()` 으로 거릅니다. 관리자가 아니면 403-3 입니다(096, 098).
- 성공한 조회는 `RsData` 없이 데이터만 응답합니다. 로그인 아이디는 본인과 관리자에게만 보여 줍니다(092).
- Spring Security 는 넣기만 하면 우리 인증을 몰라 모든 요청을 막습니다. 지금은 모두 permitAll 로 열고 CSRF 를 껐습니다(099, 100).
- 비밀번호는 BCrypt 로 저장하고 `matches` 로 비교합니다(102).
- 인증 정보를 보낸 요청은 `CustomAuthenticationFilter` 가 컨트롤러보다 먼저 확인하고, 틀리면 RsData JSON 으로 바로 거절합니다(105). Access Token 재발급도 필터 한곳에서 합니다(107).

**남은 문제**

| 문제 | 설명 |
|---|---|
| 필터와 `Rq` 가 두 번 인증한다 | 필터가 찾은 회원을 버리고 컨트롤러가 다시 찾음. 토큰이 만료된 요청은 API key 로 DB 를 두 번 조회 |
| Spring Security 는 아직 아무것도 판단하지 않는다 | 모두 permitAll. 인가는 여전히 메서드마다 `checkAdmin()`, `rq.getActor()` 를 불러야 함 |
| 관리자를 아이디로 정한다 | 역할 컬럼이 없어 관리자를 늘리려면 코드를 고쳐야 함 |
| 탈퇴·정지한 회원도 토큰 만료까지 인증된다 | 토큰 경로는 DB 를 보지 않음 |
| 쿠키 인증인데 CSRF 를 껐다 | `SameSite` 를 명시하지 않음 |
| 4부에서 넘어온 문제 | API key 만료 없음, 로그아웃해도 토큰 유효, JWT secret 이 저장소에 있음, 응답 body 의 `apiKey`, 쿠키 `Secure` 없음, 동시 가입 시 500 |
