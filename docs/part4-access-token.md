# 4부. Access Token (JWT)

[← README](../README.md) · [← 3부](part3-httponly-cookie.md) · **4부**

지금까지는 요청이 올 때마다 API key 로 DB 에서 회원을 찾았습니다. 4부에서는 서버가 서명한 JWT 를 Access Token 으로 발급하고, 서명만 확인해서 요청자를 알아내는 쪽으로 옮겨 갑니다. 이 문서는 75강(077)까지의 내용이고, 4부는 다음 강의에서 이어집니다.

## 목차

| 단원 | 커밋 | 강의 | 주제 | 핵심 질문 |
|---|---|---|---|---|
| [14](#14-api-key-대신-access-token) | 없음 | 60 ~ 63강, 67강 | API key 대신 Access Token | DB 없이 요청자를 믿을 수 있나 |
| [15](#15-jwt-만들고-읽기) | 065 ~ 073 | 64 ~ 73강 | JWT 만들고 읽기 | 서명은 어떻게 만들고 확인하나 |
| [16](#16-로그인하면-access-token-발급-인증에-사용) | 074 ~ 077 | 74 ~ 75강 | 로그인하면 Access Token 발급, 인증에 사용 | API key 와 Access Token 을 어떻게 함께 쓰나 |
| [정리](#지금까지-정리) | 078 | - | 지금까지 정리 | 남은 문제 |

각 단원은 **이 단원의 문제 → 핵심 개념 → 요청 흐름 → 다른 선택지 → 자주 하는 실수 → 커밋 → 복습 질문** 순서로 씁니다.

---

## 14. API key 대신 Access Token

### 이 단원의 문제

인증이 필요한 요청마다 `Rq.getActor()` 가 아래 쿼리를 실행합니다(61강).

```sql
SELECT * FROM member WHERE api_key = ?
```

API key 는 그 자체로는 아무 뜻이 없는 무작위 문자열이라, 진짜인지 확인하려면 DB 에 물어볼 수밖에 없습니다(62강). 요청이 많아지면 인증만으로 DB 가 바빠집니다. 회원 정보를 토큰 안에 담고, 서버만 만들 수 있는 서명을 붙이면 DB 없이도 "우리 서버가 발급한 토큰이고, 이 회원의 것"이라고 믿을 수 있습니다.

### 핵심 개념

**API key 와 Access Token**

| | API key | Access Token (JWT) |
|---|---|---|
| 내용 | 무작위 문자열 (UUID) | 회원 id, username, 발급·만료 시각 |
| 확인 방법 | DB 에서 같은 값을 찾음 | secret 으로 서명을 다시 계산해 비교 |
| 서버에 저장 | 필요 (`member.api_key`) | 필요 없음 |
| 만료 | 없음 | `exp` 시각이 지나면 거절 |
| 서버가 도중에 무효로 만들기 | DB 값을 바꾸면 끝 | 어려움 (만료를 기다려야 함) |

마지막 줄 때문에 Access Token 은 수명을 짧게 둡니다(이 프로젝트는 20분). 수명이 다하면 새로 받아야 하는데, 그때 쓸 수단으로 API key 를 계속 남겨 둡니다(60강). 오래가는 key 로 짧은 토큰을 다시 받는 구조이고, 이런 key 를 보통 Refresh Token 이라 부릅니다.

**JWT 의 모양**

JWT 는 점 두 개로 나뉜 세 부분입니다.

```
eyJhbGciOiJIUzUxMiJ9.eyJ1c2VybmFtZSI6InVzZXIxIiwiaWQiOjMsImlhdCI6...fQ.1BmgxKguYc0cLrUN...
       header                        payload                                signature
```

| 부분 | Base64URL 을 풀면 | 역할 |
|---|---|---|
| header | `{"alg":"HS512"}` | 서명 알고리즘 |
| payload | `{"username":"user1","id":3,"iat":1796864417,"exp":1796865617}` | 담은 내용(claims) |
| signature | 바이트열 | `header.payload` 를 secret 으로 HMAC-SHA512 한 값 |

- header 와 payload 는 **암호화가 아니라 인코딩**입니다. 누구나 풀어 볼 수 있으므로 비밀번호 같은 값은 넣지 않습니다.
- payload 를 한 글자라도 바꾸면 서명이 맞지 않습니다. 맞는 서명을 다시 만들려면 secret 이 있어야 하고, secret 은 서버만 가지고 있습니다(63강).
- 그래서 서버는 토큰을 저장하지 않고도, 서명이 맞으면 payload 를 믿을 수 있습니다.

**payload 에 무엇을 담나 (67강)**

토큰만 보고 요청자를 알아야 하므로 회원을 가리키는 값이 있어야 합니다. 이 프로젝트는 `id` 와 `username` 을 담습니다. 자주 바뀌는 값(닉네임 등)을 많이 넣으면, 바뀐 뒤에도 만료 전까지 옛 값이 돌아다닙니다.

### 요청 흐름

**API key 방식 (지금까지)**

```mermaid
sequenceDiagram
    participant C as Client
    participant RQ as Rq
    participant DB as DB

    C->>RQ: Authorization: Bearer {apiKey}
    RQ->>DB: SELECT * FROM member WHERE api_key = ?
    DB-->>RQ: member
    Note over RQ: 요청마다 DB 조회
```

**Access Token 방식 (목표)**

```mermaid
sequenceDiagram
    participant C as Client
    participant RQ as Rq
    participant J as JWT 검증

    C->>RQ: Authorization: Bearer {accessToken}
    RQ->>J: 서명 확인 (secret)
    J-->>RQ: payload {id, username}
    Note over RQ: DB 조회 없이 요청자를 앎
```

16단원까지는 목표의 절반입니다. 토큰으로 id 를 알아낸 뒤에도 아직 `findById` 로 DB 를 한 번 조회합니다.

### 다른 선택지

| 선택 | 이 프로젝트 | 다른 방식 |
|---|---|---|
| 요청자 확인 | 서명된 JWT | 서버 session (서버 메모리·저장소에 로그인 상태 보관), 무작위 토큰 + Redis 캐시 |
| 서명 방식 | HS512 (secret 하나로 만들고 확인) | RS256 (개인 키로 만들고 공개 키로 확인). 확인하는 서버가 여럿일 때 secret 을 나눠 주지 않아도 됨 |
| 무효화 | 짧은 만료 | 차단 목록(blacklist)을 두고 요청마다 확인 (결국 저장소 조회가 생김) |

### 자주 하는 실수

- JWT 가 암호화되어 있다고 생각하고 민감한 값을 payload 에 넣기.
- secret 을 짧게 정하기. jjwt 는 secret 길이로 알고리즘을 고르는데, 32바이트보다 짧으면 `WeakKeyException` 을 던집니다. 64바이트 이상이면 HS512 입니다.
- Access Token 수명을 길게 잡기. 도중에 무효로 만들 수 없으므로 유출되면 만료될 때까지 쓰입니다.

### 커밋

이 단원은 개념 설명이라 커밋이 없습니다.

### 복습 질문

<details>
<summary>API key 를 확인할 때 꼭 DB 가 필요한 이유는?</summary>

API key 는 뜻이 없는 무작위 문자열이라, 진짜인지는 DB 에 같은 값이 있는지로만 알 수 있습니다.
</details>

<details>
<summary>payload 의 <code>id</code> 를 4 로 바꿔 보내면?</summary>

서명이 맞지 않아 거절됩니다. 맞는 서명을 다시 만들려면 secret 이 필요합니다.
</details>

<details>
<summary>Access Token 의 수명을 짧게 두는 이유는?</summary>

서버가 저장하지 않으므로 발급한 뒤에는 무효로 만들기 어렵습니다. 유출됐을 때 쓰일 수 있는 시간을 줄이려는 것입니다.
</details>

---

## 15. JWT 만들고 읽기

### 이 단원의 문제

jjwt 라이브러리로 JWT 를 만들고, 서명을 확인하고, payload 를 꺼내는 코드를 준비합니다. 학습 테스트로 사용법을 먼저 익히고, 자주 쓰는 동작을 `Ut.jwt` 와 `AuthTokenService` 로 감쌉니다. 아직 컨트롤러는 바뀌지 않습니다.

### 핵심 개념

**jjwt 의존성 세 개**

| 모듈 | 범위 | 역할 |
|---|---|---|
| `jjwt-api` | `implementation` | 코드에서 부르는 인터페이스 (`Jwts`, `Keys`, `Claims`) |
| `jjwt-impl` | `runtimeOnly` | 실제 구현 |
| `jjwt-jackson` | `runtimeOnly` | payload 를 JSON 으로 바꾸고 읽음 |

코드가 구현 클래스에 직접 의존하지 않도록 api 만 컴파일 범위에 둡니다.

**만들기와 확인하기**

```java
SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));

// 만들기
String jwt = Jwts.builder()
        .claims(Map.of("id", 3, "username", "user1"))
        .issuedAt(issuedAt)      // iat
        .expiration(expiration)  // exp
        .signWith(key)
        .compact();

// 확인하고 payload 꺼내기
Claims claims = Jwts.parser()
        .verifyWith(key)
        .build()
        .parseSignedClaims(jwt)
        .getPayload();
```

`parseSignedClaims` 는 문제가 있으면 예외를 던집니다.

| 상황 | 예외 |
|---|---|
| 다른 secret 으로 서명됨 (위조) | `SignatureException` |
| `exp` 가 지남 | `ExpiredJwtException` |
| 형식이 깨짐 | `MalformedJwtException` 등 |

`Ut.jwt.isValid` 와 `Ut.jwt.payload` 는 이 예외들을 한곳에서 받아 `false` 나 `null` 로 바꿉니다.

**나눠 맡기**

| 클래스 | 아는 것 | 하는 일 |
|---|---|---|
| `Ut.jwt` | jjwt 사용법 | 문자열 secret 과 `Map` 으로 JWT 만들기·확인·payload 꺼내기 |
| `AuthTokenService` | 우리 서비스의 토큰 규칙 | secret·만료 시간, payload 에 `id`·`username` 을 담고 꺼내기 |

**설정 파일로 옮긴 값**

```yaml
custom:
  jwt:
    secretKey: abcdefghijklmnopqrstuvwxyz0123456789...  # 108바이트
  accessToken:
    expirationSeconds: 1200  # 20분
```

```java
@Value("${custom.accessToken.expirationSeconds}")
private int expireSeconds;

@Value("${custom.jwt.secretKey}")
private String secret;
```

### 요청 흐름 (073 기준)

이 단원은 HTTP 요청이 아니라 서비스 안의 흐름입니다.

```mermaid
sequenceDiagram
    participant T as 호출하는 쪽
    participant A as AuthTokenService
    participant U as Ut.jwt
    participant J as jjwt

    T->>A: genAccessToken(member)
    A->>U: toString(secret, 1200, {id, username})
    U->>J: Jwts.builder()...signWith(key).compact()
    J-->>T: "eyJhbGciOiJIUzUxMiJ9..."

    T->>A: payload(accessToken)
    A->>U: payload(secret, accessToken)
    U->>J: parser().verifyWith(key)...parseSignedClaims()
    alt 서명·만료·형식 모두 정상
        J-->>U: Claims
        U-->>A: Map (id, username, iat, exp)
        A-->>T: {id, username}
    else 예외
        U-->>A: null
        A-->>T: null
    end
```

### 다른 선택지

| 선택 | 이 프로젝트 | 다른 방식 |
|---|---|---|
| 잘못된 토큰 알리기 | `null` / `false` | 예외를 그대로 던지거나 `Optional` 로 돌려줌. 만료와 위조를 구분해야 하면 예외 종류를 살림 |
| 설정 읽기 | 필드마다 `@Value` | `@ConfigurationProperties` 로 묶어 타입 있는 객체로 받음 |
| secret 보관 | `application.yaml` | 환경 변수, 저장소에 올리지 않는 설정 파일, 비밀 관리 서비스 |
| 학습 테스트 | 저장소에 남김 | 익힌 뒤 지움. 남겨 두면 라이브러리 버전을 올릴 때 사용법이 바뀌었는지 알려 줌 |

### 자주 하는 실수

- payload 의 숫자를 `(int)` 로 바로 캐스팅하기. JSON 숫자는 크기에 따라 `Integer` 나 `Long` 으로 읽힙니다. 072 는 `Number` 로 받아 `intValue()` 를 부릅니다.
- `Ut.jwt.payload` 대신 Base64 만 풀어서 payload 를 쓰기. 서명을 확인하지 않으면 누구나 만든 토큰을 믿게 됩니다.
- secret 을 코드와 설정 파일에 그대로 두고 저장소에 올리기. 저장소를 본 사람은 누구나 아무 회원의 토큰을 만들 수 있습니다. 이 저장소는 학습용이라 그대로 두었습니다.
- 테스트와 서비스가 서로 다른 secret 을 쓰기. 073 에서 테스트도 같은 설정 값을 `@Value` 로 읽게 했습니다.

### 커밋

#### 065 jjwt 의존성과 빈 AuthTokenService 추가
**64강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/065) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/065)

```kotlin
implementation("io.jsonwebtoken:jjwt-api:0.13.0")
runtimeOnly("io.jsonwebtoken:jjwt-impl:0.13.0")
runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.13.0")
```

```java
@Service
public class AuthTokenService {
}
```

**테스트** `AuthTokenService 빈이 존재한다`(새 테스트). 전체 33개 통과.

#### 066 jjwt 로 JWT 를 만들어 보는 학습 테스트
**65강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/066) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/066)

```java
String jwt = Jwts.builder()
        .claims(Map.of("name", "Paul", "age", 23))
        .issuedAt(issuedAt)
        .expiration(expiration)
        .signWith(secretKey)
        .compact();

assertThat(jwt.split("\\.")).hasSize(3);
```

**테스트** `jjwt 로 JWT 만들기`(새 테스트): 점으로 나뉜 세 부분인지 확인. 전체 34개 통과. 출력된 토큰의 header 는 `{"alg":"HS512"}` 입니다.

#### 067 Ut.jwt.toString 으로 JWT 만들기
**66강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/067) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/067)

```java
public static String toString(String secret, int expireSeconds, Map<String, Object> body) {
    Date issuedAt = new Date();
    Date expiration = new Date(issuedAt.getTime() + 1000L * expireSeconds);

    return Jwts.builder()
            .claims(body)
            .issuedAt(issuedAt)
            .expiration(expiration)
            .signWith(secretKey(secret))
            .compact();
}
```

- 066 의 학습 코드를 한 줄로 부를 수 있게 했습니다. secret 문자열을 `SecretKey` 로 바꾸는 부분은 `private` 메서드로 뺐습니다.

**테스트** `Ut.jwt.toString 으로 JWT 만들기`(새 테스트). 전체 35개 통과.

#### 068 genAccessToken: 회원 id 와 username 을 담은 JWT 만들기
**67 ~ 68강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/068) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/068)

```java
public String genAccessToken(Member member) {
    int id = member.getId();
    String username = member.getUsername();

    return Ut.jwt.toString(
            secret,
            expireSeconds,
            Map.of("id", id, "username", username)
    );
}
```

**테스트** `authTokenService.genAccessToken(member)`(새 테스트). 전체 36개 통과. user1 토큰의 payload 를 풀면 `{"username":"user1","id":3,"iat":...,"exp":...}` 입니다.

#### 069 학습 테스트에서 JWT 서명을 확인하고 payload 꺼내기
**69강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/069) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/069)

```java
Claims claims = Jwts.parser()
        .verifyWith(secretKey)
        .build()
        .parseSignedClaims(jwt)
        .getPayload();

assertThat(new LinkedHashMap<>(claims)).containsAllEntriesOf(payload);

// 다른 secret 으로 확인하면
assertThatThrownBy(() -> Jwts.parser().verifyWith(otherKey).build().parseSignedClaims(jwt))
        .isInstanceOf(SignatureException.class);
```

- payload 에는 넣은 값 말고 `iat`, `exp` 도 있으므로 `isEqualTo` 가 아니라 `containsAllEntriesOf` 로 비교합니다.

**테스트** 학습 테스트를 확장. 전체 36개 통과.

#### 070 Ut.jwt.isValid 로 JWT 유효성 확인
**70강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/070) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/070)

```java
public static boolean isValid(String secret, String jwtStr) {
    try {
        Jwts.parser()
                .verifyWith(secretKey(secret))
                .build()
                .parseSignedClaims(jwtStr);
    } catch (Exception e) {
        return false;
    }

    return true;
}
```

**테스트** 정상 토큰은 `true`, 다른 secret·깨진 문자열(`abc.def.ghi`)·만료된 토큰(`expireSeconds = -1`)은 `false`. 전체 36개 통과.

#### 071 Ut.jwt.payload 로 payload 를 Map 으로 꺼내기
**71강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/071) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/071)

```java
public static Map<String, Object> payload(String secret, String jwtStr) {
    try {
        return new LinkedHashMap<>(
                Jwts.parser()
                        .verifyWith(secretKey(secret))
                        .build()
                        .parseSignedClaims(jwtStr)
                        .getPayload()
        );
    } catch (Exception e) {
        return null;
    }
}
```

- 호출하는 쪽이 jjwt 의 `Claims` 타입을 몰라도 되게 `Map` 으로 돌려줍니다.

**테스트** 넣은 payload 가 그대로 나오고, 다른 secret 이면 `null`. 전체 36개 통과.

#### 072 AuthTokenService.payload 로 토큰에서 회원 id·username 꺼내기
**72강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/072) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/072)

```java
public Map<String, Object> payload(String accessToken) {
    Map<String, Object> parsedPayload = Ut.jwt.payload(secret, accessToken);

    if (parsedPayload == null) return null;

    int id = ((Number) parsedPayload.get("id")).intValue();
    String username = (String) parsedPayload.get("username");

    return Map.of("id", id, "username", username);
}
```

- `iat`, `exp` 는 빼고 인증에 필요한 값만 정해진 타입으로 돌려줍니다.

**테스트** user1 토큰에서 `{id: user1 의 id, username: "user1"}` 이 나오고(`isEqualTo` 로 정확히 비교), 깨진 토큰이면 `null`. 전체 36개 통과.

#### 073 JWT secret 과 Access Token 만료 시간을 application.yaml 로 옮김
**73강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/073) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/073)

```java
// 이전
private final int expireSeconds = 60 * 60 * 24 * 365;
private final String secret = "abcdefghijklmnopqrstuvwxyz1234567890...";

// 이후
@Value("${custom.accessToken.expirationSeconds}")
private int expireSeconds;

@Value("${custom.jwt.secretKey}")
private String secret;
```

- 만료 시간이 1년에서 20분으로 바뀌었습니다.
- 테스트도 같은 설정 값을 읽습니다.

**테스트** 36개 모두 통과.

### 복습 질문

<details>
<summary><code>jjwt-impl</code> 을 <code>implementation</code> 이 아니라 <code>runtimeOnly</code> 로 두는 이유는?</summary>

코드에서는 `jjwt-api` 의 인터페이스만 쓰고, 구현 클래스는 실행할 때만 있으면 되기 때문입니다. 구현 클래스를 실수로 직접 쓰는 것도 컴파일 단계에서 막힙니다.
</details>

<details>
<summary><code>Ut.jwt.payload</code> 가 <code>null</code> 을 돌려주는 경우는?</summary>

서명이 맞지 않을 때, 만료됐을 때, 형식이 깨졌을 때입니다. 셋 다 `parseSignedClaims` 가 예외를 던지고, 그 예외를 받아 `null` 로 바꿉니다.
</details>

<details>
<summary>payload 비교에 <code>isEqualTo</code> 대신 <code>containsAllEntriesOf</code> 를 쓰는 이유는?</summary>

jjwt 가 `iat`, `exp` 를 함께 넣기 때문에, 우리가 넣은 값만 들어 있는지 비교하면 항상 다릅니다.
</details>

---

## 16. 로그인하면 Access Token 발급, 인증에 사용

### 이 단원의 문제

`AuthTokenService` 로 토큰을 만들고 읽을 수 있게 됐지만, 아직 아무도 쓰지 않습니다. 로그인할 때 Access Token 을 발급하고, `Rq.getActor()` 가 Access Token 을 먼저 보도록 바꿉니다. API key 도 계속 함께 받습니다(74 ~ 75강).

### 핵심 개념

**두 값을 함께 보내는 방법**

| 클라이언트 | 보내는 곳 | 모양 |
|---|---|---|
| 앱 | `Authorization` header | `Bearer {apiKey} {accessToken}` |
| 웹 | 쿠키 (브라우저가 자동으로) | `apiKey=...`, `accessToken=...` |

header 의 `Bearer ` 뒤를 공백으로 나눠 앞은 API key, 뒤는 Access Token 으로 읽습니다. Access Token 은 없어도 됩니다. 이 모양은 이 프로젝트만의 약속이고, 표준은 `Bearer` 뒤에 토큰 하나만 둡니다.

**누구로 인증하나**

| API key | Access Token | 결과 |
|---|---|---|
| 없음 | (상관없음) | 401-1 |
| 있음 | 유효함 | Access Token 의 회원 |
| 있음 | 없음, 만료, 위조 | API key 의 회원 (없으면 401-3) |

API key 는 필수, Access Token 은 선택입니다(75강). Access Token 이 유효하면 API key 로는 DB 를 찾지 않습니다. 둘의 주인이 달라도 Access Token 이 이깁니다.

**`AuthTokenService` 는 `MemberService` 를 거쳐서**

`AuthTokenService` 의 메서드는 패키지 안에만 공개하고, 컨트롤러와 `Rq` 는 `MemberService.genAccessToken`, `MemberService.payload` 를 부릅니다. 회원과 관련된 일은 `MemberService` 한 곳에 물어보게 하려는 것입니다.

### 요청 흐름 (077 기준)

**주고받는 메시지**

```http
POST /api/v1/members/login
Content-Type: application/json

{"username": "user1", "password": "1234"}
```

```http
HTTP/1.1 200
Set-Cookie: apiKey=user1; Path=/; HttpOnly
Set-Cookie: accessToken=eyJhbGciOiJIUzUxMiJ9...; Path=/; HttpOnly
Content-Type: application/json

{"resultCode": "200-1", "msg": "유저1님 환영합니다.", "data": {"item": {"id": 3, ...}, "apiKey": "user1", "accessToken": "eyJhbGciOiJIUzUxMiJ9..."}}
```

```http
GET /api/v1/members/me
Authorization: Bearer user1 eyJhbGciOiJIUzUxMiJ9...
```

**서버 안의 흐름**

```mermaid
sequenceDiagram
    participant C as Client
    participant RQ as Rq
    participant MS as MemberService
    participant H as GlobalExceptionHandler

    C->>RQ: rq.getActor()
    alt Authorization header 있음 (앱)
        Note over RQ: "Bearer " 뒤를 공백으로 나눔 - apiKey, accessToken
    else header 없음 (웹)
        Note over RQ: apiKey 쿠키, accessToken 쿠키
    end
    alt apiKey 가 비어 있음
        RQ-->>H: ServiceException 401-1
        H-->>C: 401 401-1
    end
    RQ->>MS: payload(accessToken)
    alt 토큰이 유효함
        MS-->>RQ: {id, username}
        RQ->>MS: findById(id)
        MS-->>RQ: member
    else 없음, 만료, 위조
        MS-->>RQ: null
        RQ->>MS: findByApiKey(apiKey)
        alt 회원 없음
            RQ-->>H: ServiceException 401-3
            H-->>C: 401 401-3
        else 회원 있음
            MS-->>RQ: member
        end
    end
    RQ-->>C: actor
```

토큰이 유효해도 `findById` 로 DB 를 한 번 조회합니다. 조회 기준이 `api_key` 에서 기본 키 `id` 로 바뀐 것일 뿐, 조회 자체를 없애는 것은 다음 단계입니다.

### 다른 선택지

| 선택 | 이 프로젝트 | 다른 방식 |
|---|---|---|
| header 모양 | `Bearer {apiKey} {accessToken}` | `Authorization: Bearer {accessToken}` 만 보내고, API key(Refresh Token)는 재발급 API 를 부를 때만 따로 보냄 |
| 토큰이 만료됐을 때 | 조용히 API key 로 인증 | 401 을 주고, 클라이언트가 재발급 API 를 불러 새 토큰을 받음 |
| 토큰으로 찾은 회원 | `findById` 로 DB 조회 (임시) | payload 의 값으로 회원 객체를 바로 만듦 |

### 자주 하는 실수

- 로그인 테스트에서 쿠키를 복사해 붙이다가 다른 쿠키를 검사하기. 예를 들어 `accessTokenCookie` 를 꺼내 놓고 `apiKeyCookie.isHttpOnly()` 를 확인하면, accessToken 쿠키의 HttpOnly 가 빠져도 테스트가 통과합니다.
- 로그아웃에서 새로 생긴 쿠키(`accessToken`)를 지우지 않기. 075 는 두 쿠키를 모두 지우고, 074 의 테스트가 이를 확인합니다.
- Access Token 이 유효한지 확인하지 않고 payload 의 `id` 를 쓰기. 서명을 확인한 `MemberService.payload` 를 거쳐야 합니다.
- 우선순위를 테스트하지 않기. 076 은 API key 와 Access Token 의 주인을 일부러 다르게 해서 어느 쪽이 쓰였는지 구분합니다.

### 커밋

#### 074 🔴 로그인하면 accessToken 을 발급하고 로그아웃하면 지우는지 테스트
**74강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/074) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/074)

```java
// 로그인
.andExpect(jsonPath("$.data.accessToken").isNotEmpty())
...
Cookie accessTokenCookie = result.getResponse().getCookie("accessToken");
assertThat(accessTokenCookie.getValue()).isNotBlank();
assertThat(accessTokenCookie.getPath()).isEqualTo("/");
assertThat(accessTokenCookie.isHttpOnly()).isTrue();

// 로그아웃
assertThat(accessTokenCookie.getValue()).isEmpty();
assertThat(accessTokenCookie.getMaxAge()).isEqualTo(0);
```

**테스트** `로그인`, `로그아웃` 에 accessToken 검사를 더했습니다. 둘 다 실패합니다. 실패 2개, 전체 36개.

#### 075 🟢 로그인할 때 accessToken 을 발급하고 로그아웃할 때 지움
**74강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/075) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/075)

```java
// ApiV1MemberController.login
String accessToken = memberService.genAccessToken(member);

rq.setCookie("apiKey", member.getApiKey());
rq.setCookie("accessToken", accessToken);

return new RsData<>(
        "200-1",
        "%s님 환영합니다.".formatted(member.getName()),
        new MemberLoginResBody(new MemberDto(member), member.getApiKey(), accessToken)
);

// logout
rq.deleteCookie("apiKey");
rq.deleteCookie("accessToken");

// MemberService
public String genAccessToken(Member member) {
    return authTokenService.genAccessToken(member);
}
```

- `AuthTokenService.genAccessToken`, `payload` 는 `public` 을 떼어 패키지 안에만 공개했습니다. 같은 패키지의 `AuthTokenServiceTest` 는 그대로 부를 수 있습니다.

**테스트** 074 의 실패 2개가 통과해 전체 36개 통과.

#### 076 🔴 accessToken 이 있으면 그것으로 인증하는지 테스트
**75강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/076) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/076)

```java
String accessToken = memberService.genAccessToken(accessTokenOwner);  // user2

mvc.perform(
        get("/api/v1/members/me")
                .header("Authorization", "Bearer " + apiKeyOwner.getApiKey() + " " + accessToken)  // user1 의 key
)
```

**테스트** 새 테스트 3개. 모두 실패합니다. 실패 3개, 전체 39개.
- `Bearer {user1 apiKey} {user2 accessToken}` → `data.id` 가 user2. 지금은 `Bearer ` 뒤 전체를 API key 로 읽어 401-3.
- `Bearer {user1 apiKey} wrong-access-token` → user1. 같은 이유로 401-3.
- `apiKey` 쿠키(user1) + `accessToken` 쿠키(user2) → user2. 지금은 API key 쿠키만 봐서 user1.

#### 077 🟢 getActor 가 accessToken 을 먼저 보고, 안 되면 apiKey 로 인증
**75강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/077) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/077)

```java
// 이전
apiKey = headerAuthorization.substring("Bearer ".length()).trim();
...
return memberService.findByApiKey(apiKey).orElseThrow(...);

// 이후
String[] tokens = headerAuthorization.substring("Bearer ".length()).trim().split(" ", 2);

apiKey = tokens[0];
accessToken = tokens.length == 2 ? tokens[1].trim() : "";
...
Member member = findByAccessToken(accessToken).orElse(null);

if (member == null) {
    member = memberService.findByApiKey(apiKey)
            .orElseThrow(() -> new ServiceException("401-3", "API 키가 유효하지 않습니다."));
}

private Optional<Member> findByAccessToken(String accessToken) {
    if (accessToken.isBlank()) return Optional.empty();

    Map<String, Object> payload = memberService.payload(accessToken);

    if (payload == null) return Optional.empty();

    int id = (int) payload.get("id");

    return memberService.findById(id);
}
```

- 헤더가 없으면 `apiKey`, `accessToken` 쿠키를 함께 읽습니다.
- `MemberService` 에 `findById`, `payload` 를 더했습니다.
- `payload.get("id")` 는 072 에서 이미 `int` 로 바꿔 두었으므로 여기서는 바로 캐스팅합니다.

**테스트** 076 의 실패 3개가 통과해 전체 39개 통과(회원 14, 토큰 4, 글 14, 댓글 7).

### 복습 질문

<details>
<summary><code>Authorization: Bearer user1</code> 만 보내면?</summary>

Access Token 이 없으므로 API key `user1` 로 DB 에서 찾아 user1 로 인증됩니다. 2 ~ 3부와 같은 동작입니다.
</details>

<details>
<summary>20분이 지나 Access Token 이 만료된 쿠키를 계속 보내면?</summary>

`payload` 가 `null` 이므로 API key 쿠키로 인증됩니다. 요청은 성공하지만 매번 `api_key` 로 DB 를 조회하던 예전 상태로 돌아갑니다.
</details>

<details>
<summary>API key 와 Access Token 의 주인이 다르면 누구로 인증되나?</summary>

Access Token 이 유효하면 Access Token 의 주인입니다. 076 의 테스트가 이 규칙을 지킵니다.
</details>

---

## 지금까지 정리

**078** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/078) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/078) — 3부 13단원과 4부 문서, README 를 갱신한 커밋입니다. 코드 변경은 없습니다 (테스트 39개 통과).

- API key 는 DB 에서 찾아야만 확인할 수 있습니다. JWT 는 secret 으로 서명을 확인하면 되므로 서버가 저장하지 않아도 됩니다(14단원).
- `Ut.jwt` 는 jjwt 사용법을, `AuthTokenService` 는 우리 토큰의 규칙(secret, 20분 만료, payload 의 `id`·`username`)을 맡습니다(065 ~ 073).
- 로그인하면 API key 와 Access Token 을 body 와 HttpOnly 쿠키로 함께 내려주고, 로그아웃하면 둘 다 지웁니다(075).
- `Rq.getActor()` 는 Access Token 을 먼저 보고, 없거나 유효하지 않으면 API key 로 인증합니다(077).

**남은 문제**

| 문제 | 설명 |
|---|---|
| 토큰이 유효해도 DB 를 조회한다 | `findById(id)` 가 임시로 남아 있음 |
| 만료된 Access Token 을 다시 발급하지 않는다 | 20분이 지나면 매 요청이 API key 로 DB 를 조회함 |
| API key 가 필수이고 만료되지 않는다 | Access Token 이 있어도 API key 를 함께 보내야 하고, 유출되면 계속 쓸 수 있음 |
| 로그아웃해도 Access Token 은 만료까지 유효하다 | 서버가 토큰을 저장하지 않으므로 무효로 만들 수 없음 |
| JWT secret 이 저장소에 있다 | `application.yaml` 을 본 사람은 누구나 토큰을 만들 수 있음 |
| header 모양이 표준이 아니다 | `Bearer {apiKey} {accessToken}` 은 이 프로젝트만의 약속 |
| 3부에서 넘어온 문제 | CSRF(`SameSite` 미지정), `Secure` 없음, 응답 body 의 `apiKey`, `rq.getActor()` 호출 누락, 평문 비밀번호, 동시 가입 시 500 |
