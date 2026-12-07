# 1부. API KEY 인증

[← README](../README.md) · **1부**

## 요약

| 태그 | 강의 | 내용 | 핵심 개념 |
|---|---|---|---|
| [`002`](https://github.com/tbafe26/p-14182-2/commit/002) | 1강 | 스프링부트 프로젝트 생성 | Spring Initializr, Gradle 래퍼 |
| [`003`](https://github.com/tbafe26/p-14182-2/commit/003) | 2강 | 글/댓글 REST API 추가 | REST API, `RsData`, 전역 예외 처리 |
| [`004`](https://github.com/tbafe26/p-14182-2/commit/004) | 4강 | 회원 엔티티와 샘플 회원 5명 | 엔티티, 샘플 데이터 순서 |
| [`005`](https://github.com/tbafe26/p-14182-2/commit/005) | 5강 | 글/댓글에 작성자 연결 | @ManyToOne(LAZY) |
| [`006`](https://github.com/tbafe26/p-14182-2/commit/006) | 6강 | 글 응답에 작성자 정보 추가 | DTO, 최소 공개 원칙 |
| [`007`](https://github.com/tbafe26/p-14182-2/commit/007) | 6강 | 댓글 응답에 작성자와 글 번호 추가 | DTO, 최소 공개 원칙 |
| [`008`](https://github.com/tbafe26/p-14182-2/commit/008) | 7~8강 | 테스트에 작성자 필드 검증 추가 | 응답 스펙을 테스트로 고정 |
| [`009`](https://github.com/tbafe26/p-14182-2/commit/009) | 9강 | [실험] 글 작성 시 username 으로 작성자 지정 — 사칭 가능 | 인증 정보, 사칭 |
| [`010`](https://github.com/tbafe26/p-14182-2/commit/010) | 9강 | 🔴 username 없이 글 작성하면 400 — 테스트 | 파라미터 검증, 400 vs 500 |
| [`011`](https://github.com/tbafe26/p-14182-2/commit/011) | 9강 | 🟢 요청 파라미터 검증 실패를 400 으로 응답 | ConstraintViolationException, 전역 예외 처리 |
| [`012`](https://github.com/tbafe26/p-14182-2/commit/012) | 10강 | [실험] 비밀번호 확인 추가 — 실패 응답이 제각각 | 사칭 방지, 실패 응답 불일치 |
| [`013`](https://github.com/tbafe26/p-14182-2/commit/013) | 11강 | 🔴 인증 실패는 401 로 통일 — 테스트 | 401, 실패 응답 통일 |
| [`014`](https://github.com/tbafe26/p-14182-2/commit/014) | 11~12강 | 🟢 ServiceException 으로 인증 실패 응답 통일 | ServiceException, resultCode → 상태 코드 |
| [`015`](https://github.com/tbafe26/p-14182-2/commit/015) | 13~14강 | 회원에 apiKey 추가 | apiKey, unique 제약 |
| [`016`](https://github.com/tbafe26/p-14182-2/commit/016) | 15강 | 글 작성 인증을 apiKey 로 변경 | apiKey 인증 |
| [`017`](https://github.com/tbafe26/p-14182-2/commit/017) | 15강 | 잘못된 apiKey 로 글 작성 테스트 추가 | 인증 실패 경로 테스트 |
| [`018`](https://github.com/tbafe26/p-14182-2/commit/018) | 16~17강 | 1~17강 정리: 문제 추적 표와 apiKey 의 한계 | 인증 정보, apiKey 의 한계 |

## 단계별 상세

#### 002 스프링부트 프로젝트 생성
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/002) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/002)

**무엇을** Spring Boot 4.2.0, Java 25, Gradle(Kotlin DSL) 프로젝트를 만들었습니다. 의존성은 Web MVC, Lombok, DevTools 입니다.

**왜** 이후 모든 단계가 이 뼈대 위에 쌓입니다. 래퍼(`gradlew`)가 들어 있어 Gradle 을 따로 설치하지 않아도 같은 버전으로 빌드됩니다.

**확인** `./gradlew test` 통과 (테스트 1개).

#### 003 글/댓글 REST API 추가
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/003) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/003)

**무엇을** 인증·인가를 적용할 글/댓글 API 를 갖췄습니다.

| 구분 | 내용 |
|---|---|
| 글 | `GET/POST /api/v1/posts`, `GET/PUT/DELETE /api/v1/posts/{id}` |
| 댓글 | `GET/POST /api/v1/posts/{postId}/comments`, `GET/PUT/DELETE /api/v1/posts/{postId}/comments/{id}` |
| 공통 응답 | `RsData(resultCode, msg, data)`, `resultCode` 앞자리가 HTTP 상태 코드 (`ResponseAspect`) |
| 예외 처리 | `GlobalExceptionHandler`: 없는 데이터 404, 요청 본문 검증 실패 400 |
| 기타 | 샘플 데이터(글 3, 댓글 5), SpringDoc, CORS, dev/test 프로파일 |

**왜** 지금은 누구나 글을 쓰고 지울 수 있습니다. 이후 단계에서 이 API 에 "누가 요청했는지"를 붙여 나갑니다.

**확인** `./gradlew test` 통과 (테스트 14개: 글 9, 댓글 5).

#### 004 회원 엔티티와 샘플 회원 5명
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/004) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/004)

**무엇을** `Member`(username, password, nickname) 엔티티와 `MemberRepository`, `MemberService.join` 을 만들고, 샘플 회원 5명(system, admin, user1~3, 비밀번호 `1234`)을 생성했습니다.

**왜** 인증은 "요청한 사람이 누구인지" 확인하는 일입니다. 그 "누구"에 해당하는 회원이 먼저 있어야 합니다. 회원은 글/댓글보다 먼저 만들어야 다음 단계에서 작성자로 지정할 수 있습니다.

**확인** `./gradlew test` 통과 (테스트 14개).

#### 005 글/댓글에 작성자 연결
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/005) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/005)

**무엇을** `Post`, `PostComment` 에 작성자(`author`)를 추가하고 샘플 글/댓글에 작성자를 지정했습니다. 글/댓글 작성 API 는 아직 요청한 사람을 알 수 없어서 작성자를 임시로 user1 로 고정했습니다.

```java
@ManyToOne(fetch = LAZY)
private Member author;
```

**왜** "본인 글만 수정할 수 있다" 같은 권한 체크(인가)를 하려면 글과 댓글이 작성자를 알아야 합니다. `LAZY` 로 두면 작성자 정보가 실제로 필요할 때만 조회합니다.

**확인** `./gradlew test` 통과 (테스트 14개).

#### 006 글 응답에 작성자 정보 추가
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/006) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/006)

**무엇을** `PostDto` 에 `authorId`, `authorName` 을 추가했습니다. `Member.getName()` 은 `nickname` 을 돌려줍니다.

**왜** 화면에 작성자를 보여 주려면 응답에 작성자 정보가 필요합니다. `Member` 를 통째로 넣지 않고 id 와 이름만 담습니다. 응답에는 꼭 필요한 데이터만 담는 것이 좋습니다(최소 공개 원칙).

**확인** `./gradlew test` 통과 (테스트 14개). 아직 테스트는 새 필드를 검증하지 않습니다(008 에서 추가).

#### 007 댓글 응답에 작성자와 글 번호 추가
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/007) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/007)

**무엇을** `PostCommentDto` 에 `authorId`, `authorName`, `postId` 를 추가했습니다.

**왜** 댓글만 따로 조회해도 누가 어느 글에 쓴 댓글인지 알 수 있게 합니다. 이때도 작성자나 글 객체를 통째로 넣지 않고 id 와 이름만 담습니다. 객체를 통째로 넣으면 글 안의 작성자, 그 작성자의 정보까지 응답이 불필요하게 커집니다.

**확인** `./gradlew test` 통과 (테스트 14개).

#### 008 테스트에 작성자 필드 검증 추가
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/008) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/008)

**무엇을** 글/댓글 조회·작성 테스트에 `authorId`, `authorName`, `postId` 검증을 추가했습니다.

```java
.andExpect(jsonPath("$.authorId").value(post.getAuthor().getId()))
.andExpect(jsonPath("$.authorName").value(post.getAuthor().getName()))
```

**왜** 006~007 에서 응답 스펙이 바뀌었지만 테스트는 여전히 통과했습니다. 기존 테스트가 새 필드를 보지 않기 때문입니다. 스펙이 바뀌면 테스트도 바뀐 스펙을 고정해야, 나중에 필드가 빠지거나 값이 틀어졌을 때 알 수 있습니다.

**확인** `./gradlew test` 통과 (테스트 14개).

#### 009 [실험] 글 작성 시 username 으로 작성자 지정 — 사칭 가능
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/009) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/009)

**무엇을** 글 작성 API 가 `?username=` 으로 받은 회원을 작성자로 저장합니다. 파라미터 검증을 위해 컨트롤러에 `@Validated` 를 붙였습니다.

```java
@NotBlank @Size(min = 2, max = 30) String username
```

**왜** 서버는 요청을 누가 보냈는지 스스로 알 수 없습니다. 가장 단순한 방법으로 클라이언트가 직접 알려 주게 했습니다. 하지만 이 값은 누구나 마음대로 넣을 수 있습니다.

**확인** `./gradlew test` 통과 (테스트 14개). 서버를 띄워 확인한 결과:

| 요청 | 결과 |
|---|---|
| user2 가 `username=user1` 로 작성 | 201, 작성자 "유저1" — **사칭 성공** |
| `username` 없이 작성 | 500 |
| 없는 `username` 으로 작성 | 404 `해당 데이터가 존재하지 않습니다.` |

#### 010 🔴 username 없이 글 작성하면 400 — 테스트
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/010) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/010)

**무엇을** `username` 파라미터 없이 글을 작성하면 400 `400-1`, `username-NotBlank-must not be blank` 로 응답해야 한다는 테스트를 추가했습니다.

**왜** 요청 파라미터 검증 실패는 클라이언트 잘못이므로 500 이 아니라 400 이어야 합니다. 요청 본문 검증 실패(`title-NotBlank-...`)와 같은 형식으로 응답하게 만들 것입니다.

**확인** `./gradlew test` 실패 1개 (`글 작성, without username`). 파라미터 검증 실패 시 나는 `ConstraintViolationException` 을 처리하는 곳이 없어 그대로 터집니다. 실제 서버에서는 500 입니다(009 확인 결과).

#### 011 🟢 요청 파라미터 검증 실패를 400 으로 응답
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/011) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/011)

**무엇을** `GlobalExceptionHandler` 에 `ConstraintViolationException` 처리를 추가했습니다. 위반 항목을 `필드-제약-메시지` 로 바꿔 정렬한 뒤 400 `400-1` 로 응답합니다.

**왜** 요청 본문 검증 실패(`MethodArgumentNotValidException`)와 파라미터 검증 실패(`ConstraintViolationException`)는 예외 종류가 다릅니다. 클라이언트 입장에서는 둘 다 "요청이 잘못됐다"는 같은 뜻이므로 같은 형식으로 응답합니다.

**확인** `./gradlew test` 통과 (테스트 15개).

#### 012 [실험] 비밀번호 확인 추가 — 실패 응답이 제각각
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/012) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/012)

**무엇을** 글 작성 시 `password` 도 받아서 회원의 비밀번호와 비교합니다. 다르면 `IllegalArgumentException` 을 던집니다.

**왜** 다른 회원의 username 은 알 수 있어도 비밀번호는 모르므로 사칭이 어려워집니다. 대신 실패 응답을 보면 문제가 드러납니다.

**확인** `./gradlew test` 통과 (테스트 15개). 서버를 띄워 확인한 결과:

| 요청 | 결과 |
|---|---|
| user1 / 1234 | 201 |
| user1 / 틀린 비밀번호 | **500** (기본 오류 응답) |
| 없는 username | **404** `해당 데이터가 존재하지 않습니다.` |

둘 다 "인증 실패"인데 상태 코드도 응답 형식도 다릅니다. 또한 요청마다 비밀번호를 보내야 하고, 클라이언트가 비밀번호를 저장하고 있어야 합니다.

#### 013 🔴 인증 실패는 401 로 통일 — 테스트
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/013) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/013)

**무엇을** 인증 실패 테스트 2개를 추가했습니다.

| 테스트 | 기대 응답 |
|---|---|
| 존재하지 않는 username | 401 `401-1` `존재하지 않는 회원입니다.` |
| 틀린 password | 401 `401-2` `비밀번호가 일치하지 않습니다.` |

**왜** 인증 실패는 원인과 관계없이 같은 상태 코드(401), 같은 형식(`RsData`)으로 응답해야 클라이언트가 한 가지 방식으로 처리할 수 있습니다. `resultCode` 뒷자리로 원인은 구분합니다.

**확인** `./gradlew test` 실패 2개. 없는 회원은 404, 틀린 비밀번호는 처리되지 않은 `IllegalArgumentException` 입니다.

#### 014 🟢 ServiceException 으로 인증 실패 응답 통일
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/014) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/014)

**무엇을** `resultCode` 와 `msg` 를 담는 `ServiceException` 을 만들고, 글 작성의 인증 실패를 이 예외로 바꿨습니다. 전역 핸들러는 예외의 `RsData` 를 그대로 응답하고, 상태 코드는 `resultCode` 앞자리로 설정합니다.

```java
Member actor = memberService.findByUsername(username)
        .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 회원입니다."));
if (!actor.getPassword().equals(password))
        throw new ServiceException("401-2", "비밀번호가 일치하지 않습니다.");
```

```java
@ExceptionHandler(ServiceException.class)
public RsData<Void> handle(ServiceException ex, HttpServletResponse response) {
    RsData<Void> rsData = ex.getRsData();
    response.setStatus(rsData.statusCode());
    return rsData;
}
```

**왜** `IllegalArgumentException` 같은 기존 예외는 메시지만 담을 수 있습니다. `ServiceException` 은 결과 코드까지 담으므로, 예외를 던지는 곳에서 정한 코드와 메시지가 응답까지 그대로 전달됩니다. 예외 핸들러는 `ResponseAspect` 의 대상이 아니어서 `HttpServletResponse` 로 상태 코드를 직접 설정합니다.

**확인** `./gradlew test` 통과 (테스트 17개).

#### 015 회원에 apiKey 추가
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/015) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/015)

**무엇을** `Member` 에 `apiKey` 를 추가했습니다. 회원을 만들 때 `UUID` 로 채웁니다. `username` 과 `apiKey` 에는 unique 제약을 걸었습니다.

**왜** 지금은 요청마다 username/password 를 보내야 하고, 클라이언트도 비밀번호를 저장하고 있어야 합니다. 그 대신 쓸 인증 정보로 회원마다 고유한 apiKey 를 만듭니다. apiKey 로 회원을 찾으려면 회원마다 값이 달라야 하므로 unique 를 겁니다.

**확인** `./gradlew test` 통과 (테스트 17개).

#### 016 글 작성 인증을 apiKey 로 변경
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/016) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/016)

**무엇을** 글 작성 API 가 username/password 대신 `apiKey` 로 작성자를 찾습니다. 없는 apiKey 면 401 `401-1` `존재하지 않는 apiKey 입니다.` 입니다. 테스트도 apiKey 기준으로 바꾸고, 더 이상 쓰지 않는 username/password 실패 테스트 2개는 지웠습니다.

```java
@NotBlank @Size(min = 30, max = 50) String apiKey
...
Member actor = memberService.findByApiKey(apiKey)
        .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));
```

**왜** 비밀번호가 요청마다 네트워크로 오가지 않고, 클라이언트도 비밀번호 대신 apiKey 만 저장하면 됩니다. apiKey 가 유출되는 것도 문제지만 비밀번호가 유출되는 것보다는 피해가 작습니다.

**확인** `./gradlew test` 통과 (테스트 15개: 글 10, 댓글 5).

#### 017 잘못된 apiKey 로 글 작성 테스트 추가
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/017) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/017)

**무엇을** 어떤 회원에게도 없는 apiKey(`00000000-0000-0000-0000-000000000000`)로 글을 작성하면 401 `401-1` 인지 검증하는 테스트를 추가했습니다.

**왜** 성공 경로만 테스트하면 인증 검사가 빠져도 알아채지 못합니다. 인증 실패 경로도 테스트로 고정합니다. 길이 검증(30~50자)에 걸리지 않도록 UUID 형식의 값을 씁니다.

**확인** `./gradlew test` 통과 (테스트 16개). 구현은 016 에 이미 있어서 추가하자마자 통과합니다.

#### 018 1~17강 정리: 문제 추적 표와 apiKey 의 한계
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/018) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/018)

**무엇을** README 에 "인증 방법 (현재)"와 "문제 추적" 표를 정리했습니다. 코드 변경은 없습니다.

**정리**

- 서버는 이전 요청을 기억하지 못합니다. 그래서 **모든 요청**에 "누가 보냈는지"를 알려 주는 인증 정보(신분증)가 담겨야 합니다.
- 처음에는 username(009), 다음에는 username/password(012)를 인증 정보로 썼습니다. 비밀번호가 요청마다 오가고 클라이언트에 저장되는 것은 보안상 좋지 않습니다.
- 그래서 회원마다 고유한 apiKey 를 인증 정보로 바꿨습니다(015~016).
- apiKey 방식이라고 탈취가 더 어려워지는 것은 아닙니다. 유출됐을 때 비밀번호보다 피해가 작을 뿐입니다.
- apiKey 는 외워서 쓰기 어렵습니다. 다음 단계에서는 username/password 로 **로그인**하면 apiKey 를 돌려받는 구조로 바꿉니다.

**확인** 코드 변경 없음. `./gradlew test` 통과 (테스트 16개).
