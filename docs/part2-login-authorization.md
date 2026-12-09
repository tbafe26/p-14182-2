# 2부. 로그인과 인가

[← README](../README.md) · [← 1부](part1-api-key.md) · **2부** · [3부 →](part3-httponly-cookie.md)

1부의 API key 인증을 실제로 쓸 수 있게 만듭니다. 로그인으로 API key 를 발급받고, Authorization header 로 보내고, 모든 쓰기 API 에 인증과 인가를 붙인 뒤, 반복되는 인증 코드를 한 bean 으로 모으고 인가 규칙은 엔티티로 옮깁니다.

## 목차

| 단원 | 커밋 | 강의 | 주제 | 핵심 질문 |
|---|---|---|---|---|
| [5](#5-회원가입과-로그인) | 019 ~ 025 | 18 ~ 20강 | 회원가입과 로그인 | API key 는 어떻게 발급받나 |
| [6](#6-authorization-header-와-bearer) | 026 ~ 029 | 23 ~ 25강 | Authorization header 와 Bearer | API key 는 어디에 담아 보내나 |
| [7](#7-쓰기-api-인증인가) | 030 ~ 036 | 27 ~ 30강 | 쓰기 API 인증·인가 | 누가 무엇을 할 수 있나 |
| [8](#8-request-scope-로-인증-로직-모으기) | 037 ~ 039 | 31 ~ 33강 | Request Scope 로 인증 로직 모으기 | 컨트롤러마다 반복되는 인증 코드를 어떻게 없애나 |
| [9](#9-인가-규칙의-위치와-내-정보-api) | 042 ~ 047 | 35 ~ 40강 | 인가 규칙의 위치와 내 정보 API | 인가 규칙은 어디에 두나 |
| [정리](#2부-정리) | 040 | 34강 | 2부 정리 | 남은 문제 |

각 단원은 **이 단원의 문제 → 핵심 개념 → 요청 흐름 → 다른 선택지 → 자주 하는 실수 → 커밋 → 복습 질문** 순서로 씁니다.

---

## 5. 회원가입과 로그인

### 이 단원의 문제

1부가 끝난 시점에는 API key 를 알려면 H2 콘솔에서 DB 를 직접 조회해야 합니다. 사람이 기억하는 것은 username/password 이고, 요청에 담는 것은 API key 입니다. 둘을 이어 주는 로그인 API 와, 그 전에 필요한 회원가입 API 를 만듭니다.

### 핵심 개념

**로그인 = 자격 증명을 한 번 확인하고 API key 를 돌려주기**

```
POST /api/v1/members/login  { username, password }
→ 200  { item: { id, createDate, modifyDate, name }, apiKey }
```

비밀번호는 로그인할 때 한 번만 오가고, 이후 요청은 API key 로 합니다. 로그인 응답은 회원 정보(`item`)와 `apiKey` 를 나눠 담습니다. `MemberDto` 에는 key 를 넣지 않으므로, 다른 API 가 회원 정보를 응답할 때 key 가 섞여 나갈 일이 없습니다.

**201 Created 와 409 Conflict**

| status | 의미 | 이 단원의 예 |
|---|---|---|
| 201 Created | 새 자원이 만들어짐 | 회원가입 성공 |
| 409 Conflict | 요청 자체는 올바르지만 현재 상태와 충돌 | 이미 있는 아이디로 가입 |
| 400 Bad Request | 요청 형식이 틀림 | username 이 1글자 |

아이디 중복은 형식 문제가 아니라 "이미 그 아이디가 있다"는 상태 문제이므로 400 이 아니라 409 입니다.

**규칙은 서비스에 둔다**

| 계층 | 맡는 일 |
|---|---|
| 컨트롤러 | HTTP 요청을 받아 서비스 호출, 결과를 응답으로 변환 |
| 서비스 | "아이디는 중복될 수 없다" 같은 도메인 규칙 |

중복 확인이 컨트롤러에 있으면 API 를 거치지 않는 가입(샘플 데이터 생성 등)에는 규칙이 적용되지 않습니다. 022 에서 `MemberService.join` 안으로 옮겼습니다.

**리팩토링 전에 테스트로 안전망 만들기**

022 는 동작을 바꾸지 않고 코드 위치만 옮기는 🔵 리팩토링입니다. 옮긴 뒤에도 409 가 그대로 나오는지 확인하려면 옮기기 전에 그 동작을 테스트로 고정해야 합니다. 021 이 그 역할을 합니다.

### 요청 흐름 (025 기준)

**주고받는 메시지 (로그인)**

```http
POST /api/v1/members/login
Content-Type: application/json

{"username": "user1", "password": "1234"}
```

```http
HTTP/1.1 200
Content-Type: application/json

{
  "resultCode": "200-1",
  "msg": "유저1님 환영합니다.",
  "data": {
    "item": {"id": 3, "createDate": "...", "modifyDate": "...", "name": "유저1"},
    "apiKey": "3f2b8c1e-..."
  }
}
```

**서버 안의 흐름 (로그인)**

```mermaid
sequenceDiagram
    participant C as Client
    participant D as DispatcherServlet
    participant MC as ApiV1MemberController
    participant MS as MemberService
    participant H as GlobalExceptionHandler

    C->>D: POST /api/v1/members/login
    Note over D: JSON 본문을 MemberLoginReqBody 로 변환, @Valid 검증
    D->>MC: login(reqBody)
    MC->>MS: findByUsername(username)
    alt 회원 없음
        MC-->>H: ServiceException 401-1
        H-->>C: 401 401-1
    else 비밀번호 다름
        MC-->>H: ServiceException 401-2
        H-->>C: 401 401-2
    else 확인 성공
        Note over MC: MemberLoginResBody(new MemberDto(member), member.getApiKey())
        MC-->>C: 200 200-1 (item, apiKey)
    end
```

**서버 안의 흐름 (회원가입, 022 이후)**

```mermaid
sequenceDiagram
    participant C as Client
    participant D as DispatcherServlet
    participant MC as ApiV1MemberController
    participant MS as MemberService
    participant H as GlobalExceptionHandler

    C->>D: POST /api/v1/members
    D->>MC: join(reqBody)
    MC->>MS: join(username, password, nickname)
    alt 같은 username 이 이미 있음
        Note over MS: 중복 확인은 서비스 안에서 (022)
        MS-->>H: ServiceException 409-1
        H-->>C: 409 409-1
    else 새 username
        MS-->>MC: 저장된 member
        MC-->>C: 201 201-1 (MemberDto)
    end
```

샘플 데이터 생성(`BaseInitData`)도 `MemberService.join` 을 부르므로, 중복 확인이 서비스에 있으면 컨트롤러를 거치지 않는 가입에도 같은 규칙이 적용됩니다.

### 다른 선택지

| 선택 | 이 프로젝트 | 다른 방식 |
|---|---|---|
| 로그인 실패 메시지 | 없는 아이디(401-1)와 틀린 비밀번호(401-2) 구분 | 하나로 통합해 가입 여부를 숨김 |
| key 발급 시점 | 로그인 응답 | 회원가입 응답에서 바로 발급 |
| 비밀번호 저장 | 평문 저장, 문자열 비교 | `PasswordEncoder`(BCrypt 등)로 해시해 저장하고 `matches()` 로 비교 |

### 자주 하는 실수

- 중복 확인을 컨트롤러에만 두기. 다른 경로의 가입에는 규칙이 빠집니다.
- 중복 확인만 믿기. 같은 아이디로 거의 동시에 두 요청이 오면 둘 다 확인을 통과할 수 있습니다. `username` 의 unique 제약이 마지막에 막아 주지만, 그 예외(`DataIntegrityViolationException`)를 처리하는 코드가 없으므로 500 으로 나갑니다.
- 로그인 응답에 `Member` 엔티티를 그대로 넣기. password 까지 응답에 실립니다.

### 커밋

#### 019 🔴 회원가입 테스트
**18강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/019) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/019)

회원을 만드는 API 가 없었습니다. 회원가입 API 의 응답 스펙을 테스트로 먼저 정하고, 테스트가 컴파일되도록 비어 있는 `ApiV1MemberController`(`/api/v1/members`)만 만들었습니다.

**테스트** `회원가입`: `{"username": "usernew", "password": "1234", "nickname": "무명"}` 으로 가입 → 201 `201-1` `무명님 환영합니다. 회원가입이 완료되었습니다.`, `data` 에 `id`, `createDate`, `modifyDate`, `name`. 실패합니다(`join` 메서드가 없음).

#### 020 🟢 회원가입 구현
**18강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/020) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/020)

`ApiV1MemberController.join` 과 응답용 `MemberDto` 를 만들었습니다.

```java
public record MemberJoinReqBody(
        @NotBlank @Size(min = 2, max = 30) String username,
        @NotBlank @Size(min = 2, max = 30) String password,
        @NotBlank @Size(min = 2, max = 30) String nickname
) {}

@PostMapping
@Transactional
public RsData<MemberDto> join(@RequestBody @Valid MemberJoinReqBody reqBody) {
    memberService.findByUsername(reqBody.username)
            .ifPresent(_ -> {
                throw new ServiceException("409-1", "이미 존재하는 아이디입니다.");
            });

    Member member = memberService.join(reqBody.username, reqBody.password, reqBody.nickname);

    return new RsData<>("201-1", "%s님 환영합니다. 회원가입이 완료되었습니다.".formatted(member.getName()), new MemberDto(member));
}
```

- 요청 본문은 컨트롤러 안의 record(`MemberJoinReqBody`)로 받고 `@Valid` 로 검사합니다. 글 작성과 같은 방식입니다.
- `ifPresent(_ -> throw ...)`: 같은 username 이 있으면 409 로 막습니다. `_` 는 쓰지 않는 람다 파라미터 이름입니다(Java 22+).
- `MemberDto(id, createDate, modifyDate, name)` 에는 password 와 apiKey 가 없습니다.

**테스트** 019 의 테스트가 통과합니다. 전체 17개 통과.

#### 021 이미 있는 아이디로 회원가입하면 409 테스트 추가
**18강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/021) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/021)

020 의 중복 확인 경로에는 테스트가 없었습니다. 다음 커밋에서 이 코드를 옮기기 전에 동작을 테스트로 고정했습니다. 코드는 바꾸지 않았습니다.

**테스트** `회원가입, 이미 존재하는 아이디로 가입하면 409`: user1 로 다시 가입 → 409 `409-1` `이미 존재하는 아이디입니다.`, 그리고 가입 전후 `memberService.count()` 가 같음. 전체 18개 통과.

#### 022 🔵 아이디 중복 확인을 MemberService.join 으로 이동
**19강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/022) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/022)

중복 확인이 `ApiV1MemberController.join` 에 있었습니다. 같은 코드를 `MemberService.join` 의 시작 부분으로 옮겼습니다. 동작은 그대로입니다.

```java
// MemberService
public Member join(String username, String password, String nickname) {
    findByUsername(username)
            .ifPresent(_ -> {
                throw new ServiceException("409-1", "이미 존재하는 아이디입니다.");
            });

    Member member = new Member(username, password, nickname);
    return memberRepository.save(member);
}
```

- 컨트롤러의 `join` 은 이제 `memberService.join(...)` 을 부르고 결과를 응답으로 바꾸기만 합니다.
- `BaseInitData` 처럼 컨트롤러를 거치지 않고 `MemberService.join` 을 부르는 곳에도 같은 규칙이 적용됩니다.
- 서비스가 `ServiceException` 을 던져도 `GlobalExceptionHandler` 가 받으므로 응답은 같습니다.

**테스트** 코드만 옮겼으므로 기존 테스트 18개가 그대로 통과합니다. 021 의 테스트가 409 동작이 유지되는지 확인해 줍니다.

#### 023 🔴 로그인 테스트
**20강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/023) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/023)

API key 를 받을 방법이 없었습니다. 로그인 API 의 응답 스펙을 테스트로 먼저 정했습니다.

**테스트** `로그인`: `{"username": "user1", "password": "1234"}` 로 `POST /api/v1/members/login` → 200 `200-1` `유저1님 환영합니다.`, `data.item` 에 회원 정보(`id`, `createDate`, `modifyDate`, `name`), `data.apiKey` 에 user1 의 key. 실패합니다(`login` 메서드가 없음).

#### 024 🟢 로그인 구현
**20강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/024) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/024)

`ApiV1MemberController.login` 을 만들었습니다.

```java
public record MemberLoginResBody(MemberDto item, String apiKey) {}

@PostMapping("/login")
@Transactional(readOnly = true)
public RsData<MemberLoginResBody> login(@RequestBody @Valid MemberLoginReqBody reqBody) {
    Member member = memberService.findByUsername(reqBody.username)
            .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 아이디입니다."));

    if (!member.getPassword().equals(reqBody.password))
        throw new ServiceException("401-2", "비밀번호가 일치하지 않습니다.");

    return new RsData<>("200-1", "%s님 환영합니다.".formatted(member.getName()),
            new MemberLoginResBody(new MemberDto(member), member.getApiKey()));
}
```

- 1부 012~014 의 username/password 확인이 글 작성에서 로그인으로 옮겨 온 것입니다. 이제 비밀번호는 로그인할 때만 확인합니다.
- `@Transactional(readOnly = true)`: 로그인은 조회만 하므로 읽기 전용 트랜잭션입니다.
- `MemberLoginResBody` 는 회원 정보(`item`)와 key 를 나눠 담습니다. `MemberDto` 에 key 를 넣지 않아 다른 API 의 회원 응답에는 key 가 나가지 않습니다.

**테스트** 023 의 테스트가 통과합니다. 전체 19개 통과.

#### 025 로그인 실패 테스트 추가
**20강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/025) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/025)

024 는 성공 경로만 테스트했습니다. 실패 경로 두 개를 추가했습니다. 코드는 바꾸지 않았습니다.

**테스트**
- `로그인, 존재하지 않는 아이디면 401-1`: `nouser` 로 로그인 → 401 `401-1` `존재하지 않는 아이디입니다.`
- `로그인, 비밀번호가 틀리면 401-2`: user1 / `wrong-password` → 401 `401-2` `비밀번호가 일치하지 않습니다.`

전체 21개 통과.

### 복습 질문

<details>
<summary>아이디 중복에 400 이 아니라 409 를 쓰는 이유는?</summary>

요청 형식은 올바르고, 서버의 현재 상태(같은 아이디가 이미 있음)와 충돌하기 때문입니다. 같은 요청이라도 그 아이디가 없을 때 보냈다면 성공합니다.
</details>

<details>
<summary>021 테스트를 022 보다 먼저 추가한 이유는?</summary>

022 는 동작을 그대로 두고 코드만 옮기는 리팩토링입니다. 옮기기 전에 409 동작을 테스트로 고정해 두어야, 옮긴 뒤에도 같은 동작인지 확인할 수 있습니다.
</details>

<details>
<summary>로그인 응답에서 <code>apiKey</code> 를 <code>item</code> 안이 아니라 밖에 두는 이유는?</summary>

`item` 은 `MemberDto` 이고, `MemberDto` 는 다른 API 에서도 회원 정보 응답에 씁니다. key 를 `MemberDto` 에 넣으면 그 API 들에서도 key 가 노출됩니다. key 는 로그인 응답에만 따로 담습니다.
</details>

---

## 6. Authorization header 와 Bearer

### 이 단원의 문제

1부에서는 API key 를 `?apiKey=...` 로 보냈습니다. URL 은 서버 접근 로그, 브라우저 기록, 프록시 로그에 그대로 남아 key 가 쉽게 새어 나갑니다. 인증 정보를 header 로 옮깁니다.

### 핵심 개념

**Authorization header**

HTTP 에는 인증 정보를 담는 표준 header 가 있습니다. 형식은 `scheme credentials` 입니다.

```
Authorization: Bearer 3f2b8c1e-...
```

**Bearer scheme**

"bearer"는 "가지고 있는 사람"이라는 뜻입니다. 이 값을 가진 사람을 그대로 인증해 달라는 뜻이며, OAuth 2.0 의 access token 전달 방식(RFC 6750)으로 널리 쓰입니다. 반대로 말하면 값을 훔친 사람도 똑같이 인증됩니다. 그래서 HTTPS 로 전송해야 합니다.

**`@RequestHeader`**

```java
@RequestHeader("Authorization") String authorization
```

기본값이 `required = true` 라서 header 가 없으면 컨트롤러 메서드가 실행되기 전에 `MissingRequestHeaderException` 이 납니다. 처리하지 않으면 스프링 기본 처리로 400 이 나가지만 본문은 `RsData` 형식이 아닙니다(027). 029 에서 다른 검증 실패와 같은 형식으로 맞췄습니다.

**메서드 파라미터는 선언 순서대로 처리된다**

```java
public RsData<PostDto> write(
        @RequestBody @Valid PostWriteReqBody reqBody,               // 1
        @RequestHeader("Authorization") String authorization        // 2
)
```

본문 검증이 먼저 실패하면 header 를 확인하기 전에 `MethodArgumentNotValidException` 이 납니다. 그래서 header 없이 빈 제목을 보내는 기존 테스트는 계속 제목 검증 메시지를 받습니다.

### 요청 흐름 (029 기준)

**주고받는 메시지**

```http
POST /api/v1/posts
Authorization: Bearer 3f2b8c1e-...
Content-Type: application/json

{"title": "제목", "content": "내용"}
```

```http
HTTP/1.1 201
Content-Type: application/json

{"resultCode": "201-1", "msg": "4번 글이 작성되었습니다.", "data": {...}}
```

**서버 안의 흐름**

```mermaid
sequenceDiagram
    participant C as Client
    participant D as DispatcherServlet
    participant AR as 파라미터 처리
    participant PC as ApiV1PostController
    participant MS as MemberService
    participant H as GlobalExceptionHandler

    C->>D: POST /api/v1/posts (Authorization header)
    D->>AR: write 의 파라미터를 선언 순서대로 준비
    AR->>AR: 1. @RequestBody 변환과 @Valid 검증
    alt 본문 검증 실패
        AR-->>H: MethodArgumentNotValidException
        H-->>C: 400 400-1 title-NotBlank-...
    else 본문 통과
        AR->>AR: 2. @RequestHeader("Authorization") 읽기
        alt header 없음
            AR-->>H: MissingRequestHeaderException
            H-->>C: 400 400-1 Authorization-NotBlank-...
        else header 있음
            AR->>PC: write(reqBody, authorization)
            Note over PC: apiKey = authorization.replace("Bearer ", "")
            PC->>MS: findByApiKey(apiKey)
            alt 회원 없음
                PC-->>H: ServiceException 401-1
                H-->>C: 401 401-1
            else 회원 있음
                PC-->>C: 201 201-1
            end
        end
    end
```

header 길이 검증(`@Size(min = 30, max = 50)`)은 파라미터를 모두 준비한 뒤 `@Validated` 메서드 검증에서 일어납니다(그림에서는 생략). 흐름에서 보듯 header 확인은 본문 검증보다 뒤라서, 본문이 틀린 요청은 header 가 없어도 본문 오류로 응답합니다.

### 다른 선택지

| 방식 | 특징 |
|---|---|
| `Authorization: Bearer` (이 프로젝트) | 표준 header. proxy 서버나 로그 도구가 인증 header 로 인식해 가리는 경우가 많음 |
| `X-API-KEY` 같은 custom header | 구현은 같지만 표준이 아니라 도구 지원이 약함 |
| 쿠키 | 브라우저가 자동으로 보내 줌. 대신 CSRF 대비가 필요 |

### 자주 하는 실수

- `authorization.replace("Bearer ", "")` 로 key 를 꺼내기 (027). 접두사를 확인하지 않으므로 `Token abc` 처럼 다른 형식도 그대로 key 로 조회됩니다. 8단원에서 `startsWith("Bearer ")` 로 형식을 먼저 확인합니다.
- HTTP(평문)로 Bearer 값을 보내기. 중간에서 보면 그대로 탈취됩니다.

### 커밋

#### 026 🔴 글 작성 apiKey 를 Authorization 헤더로 보내는 테스트
**23강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/026) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/026)

글 작성은 key 를 `?apiKey=` 쿼리로 받고 있었습니다. 테스트를 header 로 보내도록 먼저 바꿨습니다.

```java
post("/api/v1/posts")
        .header("Authorization", "Bearer " + actorApiKey)
```

**테스트** `글 작성`(user1 의 key), `글 작성, with wrong apiKey`(없는 key) 두 테스트가 key 를 header 로 보냅니다. 서버는 아직 쿼리에서 key 를 찾으므로 `apiKey` 가 비었다는 400 이 나와 둘 다 실패합니다.

#### 027 🟢 글 작성 apiKey 를 Authorization 헤더에서 읽기
**23강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/027) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/027)

`ApiV1PostController.write` 가 key 를 쿼리 대신 `Authorization` header 에서 읽습니다.

```java
public RsData<PostDto> write(
        @RequestBody @Valid PostWriteReqBody reqBody,
        @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
) {
    // "Bearer {apiKey}" 형식에서 apiKey 만 꺼낸다
    String apiKey = authorization.replace("Bearer ", "");

    Member actor = memberService.findByApiKey(apiKey).orElseThrow(...);
```

- `@RequestHeader("Authorization")`: header 값을 파라미터로 받습니다. 기본이 필수라 없으면 `MissingRequestHeaderException` 이 납니다.
- `@Size(min = 30, max = 50)` 은 이제 `Bearer ` 를 포함한 길이(UUID 36자 + 7자 = 43자)를 검사합니다.
- `replace("Bearer ", "")` 는 접두사를 확인하지 않습니다. 이 문제는 8단원(038~039)에서 고칩니다.

**테스트** 026 의 테스트 2개가 통과합니다. header 없이 작성하는 테스트(기존 `without apiKey`)는 이름을 `without Authorization header` 로 바꾸고, 응답 본문은 다음 커밋에서 다루기로 하고 status 400 만 확인합니다. 전체 21개 통과.

#### 028 🔴 Authorization 헤더가 없으면 400-1 응답 테스트
**25강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/028) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/028)

header 가 없으면 스프링 기본 처리로 status 는 400 이지만 본문이 `RsData` 형식이 아니었습니다. 다른 검증 실패와 같은 형식을 기대하도록 테스트를 강화했습니다.

**테스트** `글 작성, without Authorization header`: header 없이 작성 → 400 `400-1` `Authorization-NotBlank-Required request header 'Authorization' for method parameter type String is not present`. 실패합니다(본문이 비어 있음).

#### 029 🟢 MissingRequestHeaderException 을 400-1 로 처리
**25강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/029) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/029)

`GlobalExceptionHandler` 에 `MissingRequestHeaderException` 처리를 추가했습니다.

```java
@ExceptionHandler(MissingRequestHeaderException.class)
public ResponseEntity<RsData<Void>> handle(MissingRequestHeaderException ex) {
    return new ResponseEntity<>(
            new RsData<>(
                    "400-1",
                    "%s-%s-%s".formatted(ex.getHeaderName(), "NotBlank", ex.getLocalizedMessage())
            ),
            BAD_REQUEST
    );
}
```

- `ex.getHeaderName()` 은 빠진 header 이름(`Authorization`)입니다.
- 제약 이름 자리에는 `NotBlank` 를 넣어, 값이 비었을 때의 검증 메시지(`필드-NotBlank-...`)와 같은 모양으로 맞췄습니다.

**테스트** 028 의 테스트가 통과합니다. 전체 21개 통과.

### 복습 질문

<details>
<summary>API key 를 URL 대신 header 로 보내면 무엇이 나아지나?</summary>

URL 은 접근 로그, 브라우저 기록, proxy 서버 로그, 다른 사이트로 넘어갈 때의 Referer 에 남을 수 있습니다. header 는 이런 곳에 기본으로 기록되지 않습니다. 단, 전송 중 탈취는 HTTPS 로 막아야 합니다.
</details>

<details>
<summary>header 도 없고 제목도 빈 요청을 보내면 어떤 오류가 먼저 나나?</summary>

제목 검증 오류(`MethodArgumentNotValidException`)입니다. `@RequestBody` 파라미터가 header 파라미터보다 먼저 선언되어 있어 먼저 처리됩니다.
</details>

---

## 7. 쓰기 API 인증·인가

### 이 단원의 문제

인증이 붙은 곳은 글 작성뿐입니다. 누구나 인증 없이 남의 글과 댓글을 수정·삭제할 수 있고, 댓글 작성자는 아직 user1 로 고정되어 있습니다. 나머지 쓰기 API 에 인증을 붙이고, "작성자 본인인가"를 확인하는 인가를 추가합니다.

### 핵심 개념

**인증과 인가**

| 구분 | 질문 | 실패하면 | 이 단원의 예 |
|---|---|---|---|
| 인증 (Authentication) | 요청자가 누구인가 | 401 Unauthorized | header 의 key 로 회원을 찾지 못함 |
| 인가 (Authorization) | 그 회원이 이 일을 해도 되는가 | 403 Forbidden | user2 가 user1 의 글을 수정 |

인가는 인증이 끝난 뒤에 합니다. 누구인지 모르면 권한을 따질 수 없기 때문입니다.

```java
Member actor = ...;                          // 인증
Post post = postService.findById(id).get();

if (!actor.equals(post.getAuthor()))         // 인가
    throw new ServiceException("403-1", "글 수정 권한이 없습니다.");
```

**Persistence Context 안에서는 같은 행이 같은 인스턴스다**

하나의 Persistence Context 안에서 같은 id 의 엔티티는 항상 같은 Java 객체입니다. 이 프로젝트에서 직접 확인한 결과는 다음과 같습니다.

| 조회 순서 | `post.getAuthor()` | 회원 조회 결과 | 같은 인스턴스인가 |
|---|---|---|---|
| 회원 → 글 | 실제 `Member` (이미 로딩된 것을 씀) | 실제 `Member` | 예 |
| 글 → 회원 | proxy | 같은 proxy 를 돌려줌 | 예 |
| 글 → Persistence Context 비움 → 회원 | proxy (이전 것) | 새 실제 `Member` | **아니요** |

컨트롤러의 인증과 인가는 한 트랜잭션(하나의 Persistence Context) 안에서 일어나므로 지금은 `this == other` 로도 맞게 비교됩니다. 문제는 세 번째처럼 **다른 Persistence Context 에서 온 객체**를 비교할 때입니다.

**proxy 와 `equals`**

기존 `equals` 는 이랬습니다.

```java
if (o == null || getClass() != o.getClass()) return false;
return id == that.id;
```

| 비교 대상 | 기존 `equals` 가 틀리는 이유 |
|---|---|
| 실제 `Member` vs proxy | proxy 는 `Member` 의 하위 클래스라 `getClass()` 가 다름 → 같은 회원인데 `false` |
| proxy 의 `id` 필드 | proxy 객체 자신의 필드는 채워지지 않음 (값은 내부의 LazyInitializer 가 가지고 있음) |

그래서 031 에서 proxy 이면 LazyInitializer 에서 실제 클래스와 id 를 꺼내 비교하도록 바꿨습니다. proxy 초기화(SELECT) 없이 비교할 수 있습니다.

```java
private static int persistentId(BaseEntity entity) {
    LazyInitializer initializer = HibernateProxy.extractLazyInitializer(entity);
    return initializer == null ? entity.id : (Integer) initializer.getInternalIdentifier();
}
```

`equals`, `hashCode` 에 `final` 을 붙였기 때문에 proxy 에서 호출해도 이 코드가 그대로 실행됩니다. 이때 `this` 는 proxy 객체이고 필드가 비어 있으므로, 필드를 직접 읽지 않고 LazyInitializer 를 거치는 것이 중요합니다.

**인가 테스트의 데이터 설계**

| 데이터 | 작성자 |
|---|---|
| 1번 글, 1번 댓글 | user1 |

403 을 확인하려면 작성자가 아닌 user2 로 요청해야 합니다. 댓글 작성 테스트(034)도 user1 로만 요청하면 "user1 고정" 코드가 남아 있어도 통과하므로 user2 로 바꿨습니다.

### 요청 흐름 (031 기준)

**주고받는 메시지**

```http
PUT /api/v1/posts/1
Authorization: Bearer {user2 의 API key}
Content-Type: application/json

{"title": "제목 new", "content": "내용 new"}
```

```http
HTTP/1.1 403
Content-Type: application/json

{"resultCode": "403-1", "msg": "글 수정 권한이 없습니다.", "data": null}
```

**서버 안의 흐름**

```mermaid
sequenceDiagram
    participant C as Client
    participant D as DispatcherServlet
    participant PC as ApiV1PostController
    participant MS as MemberService
    participant PS as PostService
    participant H as GlobalExceptionHandler

    C->>D: PUT /api/v1/posts/1 (Authorization header)
    D->>PC: modify(id, reqBody, authorization)
    PC->>MS: findByApiKey(apiKey)
    alt 회원 없음
        Note over PC: 인증 실패
        PC-->>H: ServiceException 401-1
        H-->>C: 401 401-1
    else actor = user2
        PC->>PS: findById(1)
        PS-->>PC: post (author = user1)
        PC->>PC: actor.equals(post.getAuthor())
        alt 작성자가 아님
            Note over PC: 인가 실패
            PC-->>H: ServiceException 403-1
            H-->>C: 403 403-1
        else 작성자 본인
            PC->>PS: modify(post, title, content)
            PC-->>C: 200 200-1
        end
    end
```

인증(누구인가)이 먼저이고, 인가(작성자인가)는 그 결과인 `actor` 가 있어야 할 수 있습니다. 글 삭제, 댓글 수정·삭제도 같은 순서입니다.

### 다른 선택지

| 선택 | 이 프로젝트 | 다른 방식 |
|---|---|---|
| 작성자 비교 | 엔티티 `equals` | `actor.getId() == post.getAuthor().getId()`. Hibernate proxy 의 id getter 는 초기화 없이 id 를 돌려주므로 이 방식도 동작함 |
| 남의 글일 때 | 403 | 404 로 응답해 글이 있다는 사실 자체를 숨김 |
| 권한 확인 위치 | 컨트롤러 | 엔티티 메서드(예: `post.checkActorCanModify(actor)`)로 옮겨 규칙을 도메인에 둠 |

### 자주 하는 실수

- 인증만 하고 인가를 빠뜨리기. 로그인한 사람이면 누구나 남의 글을 고칠 수 있게 됩니다.
- 작성자 본인으로만 테스트하기. 인가 코드가 없어도 통과합니다.
- `equals` 에서 `getClass()` 와 필드 직접 접근을 쓰기. proxy 가 섞이면 같은 회원도 다르다고 판단합니다.

### 커밋

#### 030 🔴 남의 글을 수정하면 403 테스트
**27강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/030) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/030)

글 수정은 인증 없이 누구나 할 수 있었습니다. 작성자만 수정할 수 있어야 한다는 테스트를 먼저 추가했습니다.

**테스트**
- `글 수정, 작성자가 아니면 403`(새 테스트): user2 의 key 로 1번 글(작성자 user1) 수정 → 403 `403-1` `글 수정 권한이 없습니다.` 지금은 200 이 나와 실패합니다.
- `글 수정`(기존): 작성자 user1 의 key 를 header 로 보내도록 바꿨습니다. 아직 서버가 header 를 보지 않으므로 통과합니다.

#### 031 🟢 글 수정 인증·인가, BaseEntity.equals 를 프록시에서도 동작하게 수정
**27강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/031) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/031)

`ApiV1PostController.modify` 에 인증과 인가를 넣고, 작성자 비교에 쓰는 `BaseEntity.equals` 를 proxy 에 맞게 바꿨습니다.

```java
// ApiV1PostController.modify
String apiKey = authorization.replace("Bearer ", "");
Member actor = memberService.findByApiKey(apiKey).orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));

Post post = postService.findById(id).get();

if (!actor.equals(post.getAuthor()))
    throw new ServiceException("403-1", "글 수정 권한이 없습니다.");
```

```java
// BaseEntity
@Override
public final boolean equals(Object other) {
    if (this == other) return true;
    if (!(other instanceof BaseEntity that)) return false;
    if (persistentClass(this) != persistentClass(that)) return false;

    return persistentId(this) == persistentId(that);
}
```

- 인증 코드는 글 작성(027)과 같습니다. 그 뒤에 `actor` 와 `post.getAuthor()` 를 비교하는 인가가 붙었습니다.
- `instanceof` 로 받고 `persistentClass` 로 실제 엔티티 클래스를 비교합니다. proxy 는 `Member` 의 하위 클래스라 `getClass()` 로 비교하면 같은 회원도 다르다고 판단하기 때문입니다.
- `persistentId` 는 proxy 면 LazyInitializer 에서 id 를 꺼냅니다. proxy 객체 자신의 `id` 필드는 비어 있습니다.
- `hashCode` 도 같은 id 로 계산하도록 함께 바꿨습니다. `equals` 가 같으면 `hashCode` 도 같아야 `HashSet` 같은 컬렉션이 제대로 동작합니다.
- 클래스까지 비교하므로 id 가 같은 `Member` 1번과 `Post` 1번은 다르다고 판단합니다.

**테스트** 030 의 테스트가 통과합니다. 전체 22개 통과. 이 프로젝트의 테스트는 한 Persistence Context 안에서 비교해서 기존 `equals` 로도 통과하지만, 다른 Persistence Context 의 객체와 비교하는 경우를 위해 함께 고쳤습니다(단원 앞의 "핵심 개념" 참고).

#### 032 🔴 남의 글을 삭제하면 403 테스트
**28강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/032) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/032)

글 삭제도 인증 없이 누구나 할 수 있었습니다. 수정과 같은 방식으로 테스트를 먼저 추가했습니다.

**테스트**
- `글 삭제, 작성자가 아니면 403`(새 테스트): user2 의 key 로 1번 글 삭제 → 403 `403-1` `글 삭제 권한이 없습니다.` 지금은 200 이 나와 실패합니다.
- `글 삭제`(기존): user1 의 key 를 header 로 보내도록 바꿨습니다.

#### 033 🟢 글 삭제 인증·인가
**28강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/033) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/033)

`ApiV1PostController.delete` 에 `modify` 와 같은 인증·인가를 넣었습니다.

```java
public RsData<Void> delete(
        @PathVariable int id,
        @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
) {
    ... // 인증: modify 와 같음
    if (!actor.equals(post.getAuthor()))
        throw new ServiceException("403-1", "글 삭제 권한이 없습니다.");
```

- 인증 코드가 이제 글 작성·수정·삭제 세 곳에 똑같이 있습니다.

**테스트** 032 의 테스트가 통과합니다. 전체 23개 통과.

#### 034 댓글 작성자를 인증된 회원으로 변경
**29강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/034) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/034)

005 에서 임시로 넣은 `memberService.findByUsername("user1")` 이 댓글 작성에 남아 있었습니다. `ApiV1PostCommentController.write` 가 header 의 key 로 작성자를 찾게 바꿨습니다.

```java
// 이전
Member actor = memberService.findByUsername("user1").get(); // 임시로 작성자를 user1로 지정

// 이후
String apiKey = authorization.replace("Bearer ", "");
Member actor = memberService.findByApiKey(apiKey).orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));
```

- 인가는 없습니다. 댓글 작성은 로그인한 회원이면 누구나 할 수 있습니다.

**테스트** `댓글 작성`: user1 이 아니라 user2 의 key 로 작성하고, 응답의 `authorId`, `authorName` 이 user2 인지 확인하도록 바꿨습니다. user1 로 테스트하면 고정 코드가 남아 있어도 통과하기 때문입니다. 전체 23개 통과.

#### 035 🔴 남의 댓글을 수정·삭제하면 403 테스트
**30강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/035) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/035)

댓글 수정·삭제는 인증 없이 누구나 할 수 있었습니다. 글과 같은 방식으로 테스트를 먼저 추가했습니다.

**테스트**
- `댓글 수정, 작성자가 아니면 403`, `댓글 삭제, 작성자가 아니면 403`(새 테스트): user2 의 key 로 1번 글의 1번 댓글(작성자 user1) 수정·삭제 → 403 `403-1`. 지금은 200 이 나와 둘 다 실패합니다.
- `댓글 수정`, `댓글 삭제`(기존): user1 의 key 를 header 로 보내도록 바꿨습니다.

#### 036 🟢 댓글 수정·삭제 인증·인가
**30강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/036) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/036)

`ApiV1PostCommentController` 의 `modify`, `delete` 에 인증·인가를 넣었습니다.

```java
PostComment postComment = post.findCommentById(id).get();

if (!actor.equals(postComment.getAuthor()))
    throw new ServiceException("403-1", "댓글 수정 권한이 없습니다.");   // delete 는 "댓글 삭제 권한이 없습니다."
```

- 비교 대상이 글 작성자가 아니라 **댓글** 작성자(`postComment.getAuthor()`)입니다. 남의 글에 내가 쓴 댓글은 내가 고칠 수 있습니다.
- 이로써 쓰기 API 6개(글·댓글의 작성·수정·삭제) 모두에 같은 인증 코드 두 줄이 들어갔습니다.

**테스트** 035 의 테스트 2개가 통과합니다. 전체 25개 통과.

### 복습 질문

<details>
<summary>key 가 없는 요청과 남의 글을 수정하는 요청은 각각 몇 번 status 인가?</summary>

key 가 없으면 누구인지 모르므로 401(인증 실패), 남의 글 수정은 누구인지는 알지만 권한이 없으므로 403(인가 실패)입니다.
</details>

<details>
<summary>지금 컨트롤러에서는 기존 <code>equals</code> 로도 테스트가 통과하는데, 왜 고쳤나?</summary>

인증과 인가가 같은 Persistence Context 안에서 일어나 같은 인스턴스끼리 비교되기 때문입니다. 다른 Persistence Context 에서 온 실제 엔티티와 proxy 를 비교하면 기존 `equals` 는 같은 회원을 다르다고 판단합니다.
</details>

<details>
<summary>proxy 객체의 <code>id</code> 필드를 직접 읽으면 왜 0 인가?</summary>

proxy 는 Hibernate 가 만든 하위 클래스 객체이고, 실제 값은 proxy 내부의 LazyInitializer 가 가지고 있습니다. proxy 객체 자신의 필드는 기본값(int 는 0) 그대로입니다.
</details>

---

## 8. Request Scope 로 인증 로직 모으기

### 이 단원의 문제

7단원이 끝나면 "header 에서 key 꺼내기 → 회원 조회 → 없으면 401" 코드가 컨트롤러 6군데에 있습니다. 인증 규칙을 바꾸려면 6군데를 모두 고쳐야 하고, 하나만 빠뜨려도 API 마다 응답이 달라집니다. 이 코드를 현재 요청 정보를 다루는 bean 하나로 모읍니다.

### 핵심 개념

**bean scope**

| scope | 인스턴스 | 예 |
|---|---|---|
| singleton (기본) | 애플리케이션 전체에 하나 | 컨트롤러, 서비스 |
| request | HTTP 요청마다 하나 | 이 단원의 `Rq` |

`Rq` 는 Spring 용어가 아니라 이 프로젝트에서 붙인 클래스 이름(Request 의 줄임)입니다. 핵심은 `@RequestScope` 입니다.

```java
@Component
@RequestScope
@RequiredArgsConstructor
public class Rq {
    private final MemberService memberService;
    private final HttpServletRequest req;

    public Member getActor() { ... }
}
```

**scoped proxy: singleton 이 request scope bean 을 쓰는 방법**

컨트롤러는 애플리케이션 시작 때 한 번 만들어지는데, 그때는 요청이 없으므로 `Rq` 를 만들 수 없습니다. 그래서 `@RequestScope` 는 기본으로 proxy 를 만듭니다(`proxyMode = TARGET_CLASS`).

```
컨트롤러(singleton) ──가짐──▶ Rq proxy (하나)
                                   │ rq.getActor() 호출
                                   ▼
                      현재 스레드의 요청 찾기 (RequestContextHolder, ThreadLocal)
                                   │
                                   ▼
                      그 요청의 Rq 인스턴스로 위임 (없으면 새로 만듦)
```

`Rq` 가 주입받는 `HttpServletRequest` 도 같은 방식의 proxy 라서 항상 현재 요청을 가리킵니다.

**인증 실패 응답 다시 정리**

| 상황 | 6단원까지 | 8단원 이후 |
|---|---|---|
| Authorization header 없음 | 400 `400-1` | 401 `401-1` `Authorization 헤더가 존재하지 않습니다.` |
| `Bearer ` 로 시작하지 않음 | 구분 없음 (없는 key 로 처리) | 401 `401-2` `Authorization 헤더가 Bearer 형식이 아닙니다.` |
| 없는 key | 401 `401-1` | 401 `401-3` `API 키가 유효하지 않습니다.` |

header 가 없다는 것은 형식 오류가 아니라 "누구인지 알 수 없다"는 뜻이라 401 이 맞습니다. 원인을 나눠 두면 클라이언트가 다시 로그인할지(401-3), 요청 형식을 고칠지(401-2) 판단할 수 있습니다.

### 요청 흐름 (039 기준)

**주고받는 메시지**

```http
PUT /api/v1/posts/1
Authorization: Token 3f2b8c1e-...
Content-Type: application/json

{"title": "제목 new", "content": "내용 new"}
```

```http
HTTP/1.1 401
Content-Type: application/json

{"resultCode": "401-2", "msg": "Authorization 헤더가 Bearer 형식이 아닙니다.", "data": null}
```

**서버 안의 흐름**

```mermaid
sequenceDiagram
    participant C as Client
    participant PC as ApiV1PostController
    participant P as Rq proxy
    participant RCH as RequestContextHolder
    participant RQ as 이 요청의 Rq
    participant MS as MemberService
    participant H as GlobalExceptionHandler

    C->>PC: PUT /api/v1/posts/1 (DispatcherServlet 경유)
    PC->>P: rq.getActor()
    P->>RCH: 현재 스레드의 요청은?
    RCH-->>P: 이 요청의 attributes
    Note over P: 이 요청의 Rq 를 찾고, 없으면 새로 만듦
    P->>RQ: getActor()
    Note over RQ: req.getHeader("Authorization")
    alt header 없음
        RQ-->>H: ServiceException 401-1
        H-->>C: 401 401-1
    else "Bearer " 로 시작하지 않음
        RQ-->>H: ServiceException 401-2
        H-->>C: 401 401-2
    else Bearer {key}
        RQ->>MS: findByApiKey(key)
        alt 회원 없음
            RQ-->>H: ServiceException 401-3
            H-->>C: 401 401-3
        else 회원 있음
            RQ-->>PC: actor
            Note over PC: 이후는 7단원과 같음 (글 조회, 인가, 수정)
        end
    end
```

컨트롤러는 `rq.getActor()` 한 줄만 부르고, header 를 읽고 회원을 찾는 일은 모두 `Rq` 안에서 일어납니다. 컨트롤러가 가진 것은 `Rq` proxy 하나지만, 실제로 일하는 것은 요청마다 새로 만들어지는 `Rq` 입니다.

### 다른 선택지

| 방식 | 특징 |
|---|---|
| Request Scope bean + 메서드에서 직접 호출 (이 프로젝트) | 구조가 단순. 대신 메서드마다 호출해야 함 |
| `HandlerMethodArgumentResolver` | `@LoginMember Member actor` 처럼 파라미터로 받음 |
| Filter / Interceptor | 컨트롤러 실행 전에 URL 패턴 단위로 인증 |
| Spring Security | 인증·인가를 Filter 체인으로 처리하는 표준 방식 |

### 자주 하는 실수

- 인증이 필요한 메서드에서 `rq.getActor()` 호출을 빠뜨리기. 그 API 는 인증 없이 열립니다.
- 요청 밖(스케줄러, `@Async` 스레드 등)에서 `Rq` 를 쓰기. 현재 스레드에 요청이 없어 `No thread-bound request found` 오류가 납니다.
- Request Scope bean 을 일반 singleton 필드처럼 생각하기. 필드에 들어 있는 것은 proxy 이고, 실제 인스턴스는 요청마다 다릅니다.

### 커밋

#### 037 Rq 를 @RequestScope 빈으로 추가
**31~32강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/037) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/037)

6군데에 반복된 인증 코드를 옮겨 담을 `Rq` 를 만들었습니다. 아직 컨트롤러에서 쓰지 않습니다.

```java
@Component
@RequestScope
@RequiredArgsConstructor
public class Rq {
    private final MemberService memberService;
    private final HttpServletRequest req;

    public Member getActor() {
        String headerAuthorization = req.getHeader("Authorization");

        if (headerAuthorization == null || headerAuthorization.isBlank())
            throw new ServiceException("401-1", "Authorization 헤더가 존재하지 않습니다.");

        if (!headerAuthorization.startsWith("Bearer "))
            throw new ServiceException("401-2", "Authorization 헤더가 Bearer 형식이 아닙니다.");

        String apiKey = headerAuthorization.substring("Bearer ".length()).trim();

        return memberService.findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-3", "API 키가 유효하지 않습니다."));
    }
}
```

- `@RequestScope`: 요청마다 새 `Rq` 가 만들어집니다. 다른 bean 에는 proxy 가 주입됩니다.
- `HttpServletRequest req`: header 를 파라미터로 받지 않고 현재 요청 객체에서 직접 읽습니다.
- `startsWith("Bearer ")` 로 형식을 먼저 확인하고 `substring` 으로 key 를 꺼냅니다. 027 의 `replace` 와 달리 `Token xxx` 같은 값을 걸러 냅니다.
- 실패 원인을 header 없음(401-1), 형식 오류(401-2), 없는 key(401-3)로 나눴습니다.

**테스트** 아직 아무 데서도 쓰지 않으므로 기존 테스트 25개가 그대로 통과합니다.

#### 038 🔴 인증 실패 응답을 401-1/401-2/401-3 으로 나누는 테스트
**33강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/038) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/038)

컨트롤러는 아직 직접 인증합니다. `Rq` 의 응답 스펙대로 글 작성 테스트의 기대값을 바꾸고 하나를 추가했습니다.

**테스트**
- `글 작성, without Authorization header`: 400 `400-1` → 401 `401-1` `Authorization 헤더가 존재하지 않습니다.`
- `글 작성, with wrong apiKey`: 401 `401-1` → 401 `401-3` `API 키가 유효하지 않습니다.`
- `글 작성, Authorization 헤더가 Bearer 형식이 아니면 401-2`(새 테스트): `Token {user1 의 key}` 로 작성 → 401 `401-2` `Authorization 헤더가 Bearer 형식이 아닙니다.`

세 테스트 모두 실패합니다.

#### 039 🟢 컨트롤러의 인증 코드를 rq.getActor() 로 모음
**33강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/039) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/039)

`ApiV1PostController`, `ApiV1PostCommentController` 의 쓰기 메서드 6개에서 인증 코드를 지우고 `rq.getActor()` 를 부르게 했습니다.

```java
// 이전 (6군데)
public RsData<Void> modify(
        @PathVariable int id,
        @RequestBody @Valid PostModifyReqBody reqBody,
        @NotBlank @Size(min = 30, max = 50) @RequestHeader("Authorization") String authorization
) {
    String apiKey = authorization.replace("Bearer ", "");
    Member actor = memberService.findByApiKey(apiKey).orElseThrow(...);

// 이후
public RsData<Void> modify(
        @PathVariable int id,
        @RequestBody @Valid PostModifyReqBody reqBody
) {
    Member actor = rq.getActor();
```

- 메서드 파라미터에서 `authorization` 이 사라졌습니다. header 는 `Rq` 가 `HttpServletRequest` 에서 직접 읽습니다.
- 컨트롤러 필드가 `private final MemberService memberService` 에서 `private final Rq rq` 로 바뀌었습니다.
- `@RequestHeader` 를 쓰지 않으므로 header 가 없어도 `MissingRequestHeaderException` 이 나지 않고, `Rq` 가 401-1 을 던집니다. 029 의 예외 처리는 이 API 들에서는 쓰이지 않게 되었습니다.

**테스트** 038 의 테스트 3개가 통과합니다. 글 수정·삭제, 댓글 작성·수정·삭제 테스트도 그대로 통과해 6개 메서드 모두 같은 방식으로 인증하는 것을 확인합니다. 전체 26개 통과(회원 5, 글 14, 댓글 7).

### 복습 질문

<details>
<summary>singleton 컨트롤러에 request scope bean 을 주입할 수 있는 이유는?</summary>

실제로 주입되는 것은 proxy 하나입니다. 메서드를 호출할 때마다 proxy 가 현재 스레드의 요청을 찾아 그 요청의 인스턴스로 위임합니다.
</details>

<details>
<summary>요청 두 개가 동시에 들어오면 두 요청의 <code>rq.getActor()</code> 는 서로 섞이지 않나?</summary>

섞이지 않습니다. 요청마다 다른 스레드가 처리하고, 현재 요청은 스레드별 저장소(ThreadLocal)에서 찾으므로 각 요청은 자기 `Rq` 와 `HttpServletRequest` 를 봅니다.
</details>

<details>
<summary>header 누락을 400 에서 401 로 바꾼 이유는?</summary>

header 가 없으면 서버는 요청자가 누구인지 알 수 없습니다. 이는 요청 형식 문제가 아니라 인증 실패입니다.
</details>

## 9. 인가 규칙의 위치와 내 정보 API

### 이 단원의 문제

8단원까지 끝나면 인증은 `Rq` 한곳에 모였지만, 남은 것이 셋 있습니다.

- `Rq` 를 요청마다 새로 만들고 있는데, 정말 그래야 하는지 따져 보지 않았습니다.
- "작성자만 수정·삭제할 수 있다"는 인가 규칙은 여전히 컨트롤러 4군데에 흩어져 있고, 수정 실패와 삭제 실패가 같은 코드(403-1)입니다.
- 클라이언트가 가진 API key 가 누구의 것인지, 아직 유효한지 확인할 API 가 없습니다.

### 핵심 개념

**`Rq` 는 왜 singleton 이어도 되나**

`Rq` 가 주입받는 `HttpServletRequest` 는 실제 요청 객체가 아니라 proxy 입니다. Spring 은 `HttpServletRequest` 를 주입할 때 "메서드를 부를 때마다 현재 스레드의 요청을 찾아 위임하는" 객체를 넣습니다. 그래서 `Rq` 가 하나뿐이어도 `req.getHeader(...)` 는 항상 지금 처리 중인 요청의 header 를 읽습니다.

```
Rq (singleton, 하나) ──가짐──▶ HttpServletRequest proxy
                                   │ req.getHeader("Authorization")
                                   ▼
                      현재 스레드의 요청 찾기 (RequestContextHolder)
                                   │
                                   ▼
                      그 요청의 실제 HttpServletRequest 로 위임
```

8단원에서는 `Rq` 와 `HttpServletRequest` 가 둘 다 요청마다 바뀌는 구조였습니다. 실제로는 한 겹(request proxy)만 있어도 충분합니다.

| `Rq` 가 하는 일 | scope |
|---|---|
| 요청을 읽기만 함 (`req.getHeader`, `req.getCookies`) | singleton 으로 충분 |
| 요청별 값을 **필드에 저장**함 (예: 찾은 회원을 `private Member actor` 에 캐시) | Request Scope 필요. singleton 이면 다른 요청의 값과 섞임 |

**인가 규칙은 엔티티가 가진다**

비즈니스 규칙을 둘 수 있는 곳은 서비스와 엔티티입니다. "이 글은 작성자만 수정할 수 있다"는 글 자체의 규칙이므로 `Post` 에 둡니다.

```java
// Post
public void checkActorCanModify(Member actor) {
    if (!actor.equals(author))
        throw new ServiceException("403-1", "%d번 글 수정 권한이 없습니다.".formatted(getId()));
}

public void checkActorCanDelete(Member actor) {
    if (!actor.equals(author))
        throw new ServiceException("403-2", "%d번 글 삭제 권한이 없습니다.".formatted(getId()));
}
```

컨트롤러는 `post.checkActorCanModify(actor)` 한 줄만 부릅니다. 규칙을 바꿀 때(예: 관리자도 삭제 가능) 엔티티만 고치면 됩니다.

**권한 실패 응답 다시 정리**

| 상황 | 8단원까지 | 9단원 이후 |
|---|---|---|
| 남의 글 수정 | 403 `403-1` `글 수정 권한이 없습니다.` | 403 `403-1` `1번 글 수정 권한이 없습니다.` |
| 남의 글 삭제 | 403 `403-1` `글 삭제 권한이 없습니다.` | 403 `403-2` `1번 글 삭제 권한이 없습니다.` |
| 남의 댓글 수정·삭제 | 403 `403-1` | 403 `403-1` / `403-2`, 메시지에 댓글 번호 |

**권한 체크는 테스트를 꼼꼼히**

`@NotBlank`, `@Valid` 같은 검증은 프레임워크가 하므로 버그가 날 여지가 적습니다. 인가는 개발자가 직접 `if` 를 쓰므로 빠뜨리거나 조건을 뒤집기 쉽습니다. 그래서 인증 실패(401-1/2/3)와 인가 실패(403)는 API 마다 테스트를 둡니다. 이 저장소에서는 038(401), 030·032·035(403)에서 이미 만들어 두었습니다(37~39강 내용).

**내 정보 API**

`GET /api/v1/members/me` 는 인증만 하고 그 회원을 돌려줍니다. 클라이언트는 이 API 로 "가진 API key 가 유효한가, 누구인가"를 확인합니다. 화면 상단에 로그인한 사람 이름을 보여 줄 때 쓰는 API 입니다.

### 요청 흐름 (047 기준)

**주고받는 메시지**

```http
GET /api/v1/members/me
Authorization: Bearer {user1 의 API key}
```

```http
HTTP/1.1 200
Content-Type: application/json

{"resultCode": "200-1", "msg": "유저1님의 정보입니다.", "data": {"id": 3, "createDate": "...", "modifyDate": "...", "name": "유저1"}}
```

```http
DELETE /api/v1/posts/1
Authorization: Bearer {user2 의 API key}
```

```http
HTTP/1.1 403
Content-Type: application/json

{"resultCode": "403-2", "msg": "1번 글 삭제 권한이 없습니다.", "data": null}
```

**서버 안의 흐름**

```mermaid
sequenceDiagram
    participant C as Client
    participant PC as ApiV1PostController
    participant RQ as Rq (singleton)
    participant RP as HttpServletRequest proxy
    participant P as Post
    participant H as GlobalExceptionHandler

    C->>PC: DELETE /api/v1/posts/1
    PC->>RQ: rq.getActor()
    RQ->>RP: getHeader("Authorization")
    Note over RP: 현재 스레드의 요청으로 위임
    RP-->>RQ: "Bearer {user2 key}"
    RQ-->>PC: actor = user2
    PC->>P: post.checkActorCanDelete(actor)
    alt 작성자가 아님
        P-->>H: ServiceException 403-2
        H-->>C: 403 403-2
    else 작성자 본인
        PC-->>C: 200 200-1
    end
```

8단원 그림과 비교하면 "이 요청의 Rq" 가 사라지고, 위임은 `HttpServletRequest` proxy 한 곳에서만 일어납니다. 인가 판단은 컨트롤러가 아니라 `Post` 가 합니다.

### 다른 선택지

| 선택 | 이 프로젝트 | 다른 방식 |
|---|---|---|
| 인가 규칙 위치 | 엔티티 메서드 | 서비스 메서드(`postService.checkCanModify(actor, post)`). 다른 엔티티·저장소를 조회해야 하는 규칙이면 서비스가 맞음 |
| 실패 표현 | 예외를 던짐 | `boolean canModify(actor)` 를 돌려주고 호출하는 쪽에서 예외. 화면에서 버튼을 보여 줄지 정할 때 쓰기 좋음 |
| 내 정보 경로 | `/members/me` | `/members/{id}` 에 본인 확인을 붙임. `me` 는 클라이언트가 자기 id 를 몰라도 됨 |

### 자주 하는 실수

- `Rq` 를 singleton 으로 바꾼 뒤 요청별 값을 필드에 저장하기. 동시에 들어온 다른 요청의 회원이 보일 수 있습니다.
- 인가 메서드를 만들어 두고 컨트롤러에서 부르지 않기. 엔티티로 옮겨도 "호출해야 한다"는 점은 그대로입니다.
- 내 정보 API 에서 엔티티를 그대로 반환하기. 비밀번호와 API key 가 응답에 나갑니다. `MemberDto` 로 바꿔서 돌려줍니다.

### 커밋

37~39강의 인증·권한 테스트는 앞에서 이미 만들어 두어서 이 단원에 따로 커밋이 없습니다.

#### 042 🔵 Rq 에서 @RequestScope 를 뺌
**35강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/042) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/042)

`Rq` 클래스에서 `@RequestScope` 한 줄을 지웠습니다. 이제 `Rq` 는 애플리케이션에 하나뿐인 singleton 입니다.

```java
// 이전
@Component
@RequestScope
public class Rq { ... }

// 이후
@Component
public class Rq {
    private final MemberService memberService;
    private final HttpServletRequest req;   // proxy: 현재 요청으로 위임
    ...
}
```

- `Rq` 는 `req` 를 읽기만 하고 요청별 값을 필드에 저장하지 않으므로, 요청마다 만들 필요가 없습니다.
- 컨트롤러에 주입되는 것도 이제 proxy 가 아니라 실제 `Rq` 입니다.

**테스트** 코드 동작이 같으므로 기존 26개가 그대로 통과합니다. 테스트마다 다른 회원의 key 를 보내도 각자 맞는 회원으로 인증되어, singleton `Rq` 가 매번 현재 요청을 읽는다는 것을 확인합니다.

#### 043 🔵 글·댓글 권한 체크를 엔티티 메서드로 옮김
**36강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/043) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/043)

`ApiV1PostController`, `ApiV1PostCommentController` 의 수정·삭제 메서드에 있던 작성자 비교를 `Post`, `PostComment` 의 메서드로 옮겼습니다.

```java
// 이전 (ApiV1PostController.modify)
if (!actor.equals(post.getAuthor()))
    throw new ServiceException("403-1", "글 수정 권한이 없습니다.");

// 이후
post.checkActorCanModify(actor);
```

- `Post`, `PostComment` 에 `checkActorCanModify(actor)`, `checkActorCanDelete(actor)` 를 추가했습니다.
- 컨트롤러는 `ServiceException` 을 더 이상 import 하지 않습니다.
- 응답 코드와 메시지는 아직 그대로(403-1)입니다. 구조만 바꾼 커밋입니다.

**테스트** 26개 그대로 통과. 403 테스트 4개(글·댓글 수정·삭제)가 옮긴 메서드에서도 같은 응답이 나오는 것을 확인합니다.

#### 044 🔴 수정 권한 없음은 403-1, 삭제 권한 없음은 403-2 를 기대하는 테스트
**36·38강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/044) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/044)

수정과 삭제 실패가 같은 코드이면 클라이언트는 어떤 동작이 거부됐는지 코드만으로 알 수 없습니다. 기대값을 바꿨습니다.

**테스트** user2 가 user1 의 1번 글·댓글을 수정·삭제하는 테스트 4개의 기대값 변경
- 글 수정: 403 `403-1` `1번 글 수정 권한이 없습니다.`
- 글 삭제: 403 `403-2` `1번 글 삭제 권한이 없습니다.`
- 댓글 수정: 403 `403-1` `1번 댓글 수정 권한이 없습니다.`
- 댓글 삭제: 403 `403-2` `1번 댓글 삭제 권한이 없습니다.`

네 테스트 모두 실패합니다.

#### 045 🟢 삭제 권한 실패는 403-2, 권한 실패 메시지에 번호를 넣음
**36·38강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/045) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/045)

엔티티 두 파일만 고쳤습니다. 043 에서 규칙을 한곳에 모았기 때문입니다.

```java
// PostComment
public void checkActorCanDelete(Member actor) {
    if (!actor.equals(author))
        throw new ServiceException("403-2", "%d번 댓글 삭제 권한이 없습니다.".formatted(getId()));
}
```

- `getId()` 는 `BaseEntity` 의 id 입니다. 엔티티가 자기 번호를 메시지에 넣습니다.

**테스트** 044 의 4개가 통과해 전체 26개 통과.

#### 046 🔴 내 정보 API 테스트
**40강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/046) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/046)

`ApiV1MemberControllerTest` 에 테스트 2개를 추가했습니다.

**테스트**
- `내 정보`: user1 의 key 로 `GET /api/v1/members/me` → 200 `200-1` `유저1님의 정보입니다.`, `data` 의 id·createDate·modifyDate·name 이 user1 과 같음
- `내 정보, 인증정보가 없으면 401-1`: header 없이 요청 → 401 `401-1`

아직 API 가 없어서 두 테스트 모두 실패합니다.

#### 047 🟢 내 정보 API 구현
**40강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/047) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/047)

`ApiV1MemberController` 가 `Rq` 를 주입받고 `me()` 를 추가했습니다.

```java
@GetMapping("/me")
@Transactional(readOnly = true)
public RsData<MemberDto> me() {
    Member actor = rq.getActor();

    return new RsData<>(
            "200-1",
            "%s님의 정보입니다.".formatted(actor.getName()),
            new MemberDto(actor)
    );
}
```

- 인증은 `rq.getActor()` 가 하므로, 인증 실패 401 처리는 글 API 와 똑같습니다.
- 응답은 `MemberDto` 라서 비밀번호와 API key 가 나가지 않습니다.

**테스트** 046 의 2개가 통과해 전체 28개 통과(회원 7, 글 14, 댓글 7).

### 복습 질문

<details>
<summary>8단원에서는 <code>Rq</code> 를 Request Scope 로 만들었는데, 042 에서 빼도 되는 이유는?</summary>

`Rq` 가 주입받는 `HttpServletRequest` 가 이미 현재 요청으로 위임하는 proxy 입니다. `Rq` 는 그 proxy 를 통해 읽기만 하고 요청별 값을 필드에 두지 않으므로, `Rq` 자체는 하나여도 됩니다.
</details>

<details>
<summary><code>Rq</code> 에 <code>private Member actor</code> 필드를 두고 <code>getActor()</code> 결과를 캐시하면 어떻게 되나?</summary>

singleton 에서는 모든 요청이 그 필드 하나를 같이 씁니다. user1 의 요청에서 저장한 값을 user2 의 요청이 읽을 수 있습니다. 이런 필드가 필요하면 Request Scope 로 되돌려야 합니다.
</details>

<details>
<summary>권한 체크를 엔티티로 옮기면 무엇이 좋아졌나? 045 에서 고친 파일 수로 설명해 보세요.</summary>

규칙이 엔티티 한곳에 있어서, 삭제 실패 코드를 403-2 로 바꿀 때 컨트롤러는 건드리지 않고 `Post`, `PostComment` 두 파일만 고쳤습니다.
</details>

---

## 2부 정리

**34강** · [040 이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/040) · [040 변경 내용](https://github.com/tbafe26/p-14182-2/commit/040) — README 의 "인증 방법"과 "문제 추적" 표를 갱신한 커밋입니다. 코드 변경은 없습니다 (테스트 26개 통과).

- 로그인(024)으로 username/password 를 API key 로 바꿔 받습니다. 비밀번호는 로그인할 때만 오갑니다.
- API key 는 URL 이 아니라 `Authorization: Bearer` header 로 보냅니다(027).
- 인증(누구인가, 401)과 인가(해도 되는가, 403)는 다른 질문입니다(031~036).
- 엔티티 비교는 proxy 를 고려해야 합니다(031).
- Request Scope bean(`Rq`)으로 인증 코드를 한곳에 모았습니다(039). 인증 방식 자체가 바뀐 것은 아닙니다.
- 9단원(042~047)에서 `Rq` 는 singleton 으로 바꿨고, 인가 규칙은 엔티티로 옮겼으며, 내 정보 API 를 추가했습니다. 이 단원은 040 이후에 진행했지만 강의 구분(1부 : API KEY, 40강까지)에 맞춰 2부에 둡니다.

**남은 문제**

| 문제 | 설명 |
|---|---|
| `rq.getActor()` 호출을 빠뜨릴 수 있다 | 빠뜨린 API 는 인증 없이 열림 |
| 비밀번호를 평문으로 저장·비교한다 | DB 가 유출되면 비밀번호가 그대로 드러남 |
| API key 가 만료되지 않는다 | 한 번 유출되면 계속 쓸 수 있음 |
| 동시 가입 시 unique 제약 위반이 500 으로 나간다 | `DataIntegrityViolationException` 처리 없음 |
