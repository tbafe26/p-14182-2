# 1부. API key 인증

[← README](../README.md) · **1부** · [2부 →](part2-login-authorization.md)

인증 없는 글/댓글 API 에서 출발해, 요청자를 확인하는 방법을 username → 비밀번호 → API key 순서로 바꿔 갑니다. 1부에서 인증이 붙는 곳은 글 작성 하나뿐입니다.

## 목차

| 단원 | 커밋 | 강의 | 주제 | 핵심 질문 |
|---|---|---|---|---|
| [1](#1-글댓글-rest-api) | 002 ~ 003 | 1 ~ 2강 | 글/댓글 REST API | 인증을 붙이기 전의 API 는 어떻게 생겼나 |
| [2](#2-회원과-작성자) | 004 ~ 008 | 4 ~ 8강 | 회원과 작성자 | 글의 작성자를 어떻게 저장하고 응답하나 |
| [3](#3-요청자-식별과-실패-응답-400-401) | 009 ~ 014 | 9 ~ 12강 | 요청자 식별과 실패 응답 (400, 401) | 요청자를 어떻게 확인하고, 실패하면 무엇을 응답하나 |
| [4](#4-api-key-인증) | 015 ~ 017 | 13 ~ 15강 | API key 인증 | 비밀번호 대신 무엇을 보내나 |
| [정리](#1부-정리) | 018 | 16 ~ 17강 | 1부 정리 | 남은 문제 |

각 단원은 **이 단원의 문제 → 핵심 개념 → 요청 흐름 → 다른 선택지 → 자주 하는 실수 → 커밋 → 복습 질문** 순서로 씁니다. 커밋 제목의 🔴/🟢/🔵/[실험] 표시는 [README](../README.md#커밋-따라가는-방법)에 설명이 있습니다.

---

## 1. 글/댓글 REST API

### 이 단원의 문제

인증과 인가를 배우려면 적용할 대상이 먼저 있어야 합니다. 이 단원에서는 누구나 글을 쓰고 지울 수 있는 글/댓글 API 를 준비합니다. 이후 모든 단원은 이 API 에 "누가 요청했는지"를 붙여 가는 과정입니다.

### 핵심 개념

**REST API 의 자원과 HTTP method**

URL 은 대상(자원)을, HTTP method 는 그 대상에 할 일을 나타냅니다.

| 요청 | 의미 | 성공 응답 |
|---|---|---|
| `GET /api/v1/posts` | 글 목록 조회 | 200 |
| `GET /api/v1/posts/{id}` | 글 하나 조회 | 200 |
| `POST /api/v1/posts` | 글 작성 | 201 |
| `PUT /api/v1/posts/{id}` | 글 수정 | 200 |
| `DELETE /api/v1/posts/{id}` | 글 삭제 | 200 |

댓글은 글에 속하므로 `/api/v1/posts/{postId}/comments` 아래에 같은 형태로 둡니다.

**`RsData` 와 resultCode**

쓰기 API 는 모두 `RsData(resultCode, msg, data)` 형식으로 응답합니다. `resultCode` 는 `"201-1"` 처럼 `상태코드-세부번호` 형식이고, 앞자리가 HTTP status 가 됩니다.

```java
public record RsData<T>(
        String resultCode,
        @JsonIgnore int statusCode,   // resultCode 앞자리, 응답 JSON 에는 나가지 않음
        String msg,
        T data
) { ... }
```

`ResponseAspect` 는 컨트롤러 메서드가 `RsData` 를 반환하면 그 `statusCode` 로 HTTP status 를 설정합니다. 컨트롤러는 `ResponseEntity` 로 status 를 따로 지정하지 않고 resultCode 만 정하면 됩니다.

**전역 예외 처리**

`@ControllerAdvice` 가 붙은 `GlobalExceptionHandler` 는 컨트롤러에서 던져진 예외를 받아 `RsData` 응답으로 바꿉니다. (014 에서 `@RestControllerAdvice` 로 바뀝니다.)

| 예외 | 언제 | 응답 |
|---|---|---|
| `NoSuchElementException` | 없는 id 를 조회 (`Optional.get()`) | 404 `404-1` |
| `MethodArgumentNotValidException` | `@RequestBody @Valid` 검증 실패 | 400 `400-1` `필드-제약-메시지` |
| `HttpMessageNotReadableException` | JSON 문법 오류 | 400 `400-1` |

**Profile**

| profile | DB | 용도 |
|---|---|---|
| `dev` | H2 파일 DB (`./db_dev`) | `bootRun` 으로 직접 실행 |
| `test` | H2 메모리 DB | 테스트. 실행할 때마다 새로 만들어짐 |

### 요청 흐름 (003 기준)

**주고받는 메시지**

```http
POST /api/v1/posts
Content-Type: application/json

{"title": "제목", "content": "내용"}
```

```http
HTTP/1.1 201
Content-Type: application/json

{"resultCode": "201-1", "msg": "4번 글이 작성되었습니다.", "data": {"id": 4, "title": "제목", "content": "내용", ...}}
```

**서버 안의 흐름**

```mermaid
sequenceDiagram
    participant C as Client
    participant D as DispatcherServlet
    participant A as ResponseAspect
    participant PC as ApiV1PostController
    participant PS as PostService
    participant R as PostRepository

    C->>D: POST /api/v1/posts
    Note over D: JSON 본문을 PostWriteReqBody 로 변환, @Valid 검증
    D->>A: write(reqBody) 호출 (컨트롤러 proxy)
    A->>PC: proceed()
    PC->>PS: write(title, content)
    PS->>R: save(post)
    R-->>PS: post (id 4)
    PS-->>PC: post
    PC-->>A: RsData("201-1", ...)
    Note over A: resultCode 앞자리로 response.setStatus(201)
    A-->>D: RsData
    D-->>C: 201, Jackson 이 RsData 를 JSON 으로 변환
```

없는 글을 조회하면(`GET /api/v1/posts/999`) 컨트롤러의 `Optional.get()` 에서 `NoSuchElementException` 이 나고, `GlobalExceptionHandler` 가 404 `404-1` 로 응답합니다. 이때는 컨트롤러가 `RsData` 를 반환하지 못했으므로 `ResponseAspect` 가 아니라 예외 처리 쪽이 status 를 정합니다.

### 다른 선택지

| 방식 | 장점 | 단점 |
|---|---|---|
| resultCode 앞자리로 status 결정 (이 프로젝트) | status 와 응답 본문의 코드가 어긋나지 않음 | 규칙을 모르면 status 가 어디서 정해지는지 찾기 어려움 |
| 컨트롤러마다 `ResponseEntity.status(...)` | 코드만 보고 status 를 바로 알 수 있음 | resultCode 와 status 를 따로 맞춰야 함 |

### 자주 하는 실수

- `ResponseAspect` 는 **컨트롤러** 메서드의 반환값에만 적용됩니다. `@ExceptionHandler` 메서드에는 적용되지 않으므로, 예외 처리 쪽에서는 `ResponseEntity` 나 `HttpServletResponse.setStatus()` 로 status 를 직접 정해야 합니다.

### 커밋

#### 002 스프링부트 프로젝트 생성
**1강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/002) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/002)

빈 저장소에 Spring Boot 4.2.0, Java 25, Gradle(Kotlin DSL) 프로젝트를 만들었습니다. 코드는 `@SpringBootApplication` 이 붙은 `BackApplication` 하나와, 그 애플리케이션이 뜨는지만 보는 `BackApplicationTests` 하나입니다.

- `@SpringBootApplication` 은 이 클래스가 있는 패키지(`com.back`) 아래를 스캔해 bean 을 등록하는 시작점입니다. 이후 만드는 컨트롤러·서비스가 모두 이 패키지 아래에 있어야 하는 이유입니다.
- Gradle wrapper(`gradlew`)가 함께 들어 있어 Gradle 을 따로 설치하지 않아도 같은 버전으로 빌드됩니다.

**테스트** `contextLoads`: 스프링 애플리케이션 컨텍스트가 오류 없이 뜨는지 확인. 통과.

#### 003 글/댓글 REST API 추가
**2강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/003) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/003)

빈 프로젝트에 인증 없는 글/댓글 CRUD API 를 추가했습니다. 역할별로 보면 다음과 같습니다.

- **API:** `ApiV1PostController`(`/api/v1/posts`), `ApiV1PostCommentController`(`/api/v1/posts/{postId}/comments`)
- **도메인:** `Post`, `PostComment` 엔티티와 `PostService`, `PostRepository`. 댓글은 `Post.addComment()` 로 글을 통해 추가합니다.
- **응답:** `PostDto`, `PostCommentDto`, `RsData`, 그리고 resultCode 로 status 를 정하는 `ResponseAspect`
- **예외:** `GlobalExceptionHandler` (없는 데이터 404, 본문 검증 실패와 JSON 문법 오류 400)
- **기타:** 샘플 데이터(`BaseInitData`: 글 3, 댓글 5), SpringDoc(Swagger UI), CORS, dev/test profile

쓰기 API 는 이런 모양입니다.

```java
@PostMapping
@Transactional
public RsData<PostDto> write(@RequestBody @Valid PostWriteReqBody reqBody) {
    Post post = postService.write(reqBody.title, reqBody.content);

    return new RsData<>("201-1", "%d번 글이 작성되었습니다.".formatted(post.getId()), new PostDto(post));
}
```

- `@RequestBody @Valid`: JSON 본문을 `PostWriteReqBody` record 로 바꾸고, record 필드의 `@NotBlank`, `@Size` 를 검사합니다.
- `postService.write(...)` 에는 아직 작성자가 없습니다. 누가 요청했는지 모르는 상태가 이 단원의 출발점입니다.
- 반환하는 `RsData` 의 `"201-1"` 이 `ResponseAspect` 를 거쳐 HTTP status 201 이 됩니다.

**테스트** 글 9개(작성, 제목 없음·내용 없음·JSON 문법 오류 400, 수정, 삭제, 단건 조회, 없는 글 404, 다건 조회), 댓글 5개(단건·다건 조회, 작성, 수정, 삭제). 모두 통과.

### 복습 질문

<details>
<summary>resultCode 가 <code>"404-1"</code> 이면 HTTP status 는 무엇이고, 누가 설정하나?</summary>

404 입니다. 컨트롤러가 반환한 `RsData` 라면 `ResponseAspect` 가, 예외 처리에서 만든 응답이라면 `GlobalExceptionHandler` 가 설정합니다.
</details>

<details>
<summary><code>statusCode</code> 가 응답 JSON 에 보이지 않는 이유는?</summary>

`@JsonIgnore` 가 붙어 있기 때문입니다. 같은 값이 HTTP status 와 resultCode 앞자리에 이미 들어 있어서 본문에 또 넣지 않습니다.
</details>

---

## 2. 회원과 작성자

### 이 단원의 문제

"본인 글만 수정할 수 있다"를 확인하려면 글이 작성자를 알고 있어야 합니다. 그런데 아직 회원도 없고, 글에 작성자도 없습니다. 이 단원에서는 회원을 만들고, 글/댓글에 작성자를 연결하고, 응답에 작성자 정보를 담습니다.

### 핵심 개념

**`BaseEntity` 와 `@MappedSuperclass`**

모든 엔티티가 공통으로 가지는 `id`, `createDate`, `modifyDate` 를 `BaseEntity` 에 모았습니다. `@MappedSuperclass` 는 자기 테이블은 없고, 필드만 하위 엔티티 테이블의 컬럼으로 물려줍니다. `createDate`, `modifyDate` 는 JPA Auditing(`@CreatedDate`, `@LastModifiedDate`)이 저장·수정 시점에 채웁니다.

**`@ManyToOne` 과 외래키**

```java
@ManyToOne(fetch = LAZY)
private Member author;
```

글 여러 개가 회원 하나를 가리키므로 `@ManyToOne` 입니다. DB 에는 `post.author_id` 외래키 컬럼이 생깁니다.

**지연 로딩(LAZY)과 proxy**

`LAZY` 로 두면 글을 조회할 때 작성자를 같이 조회하지 않습니다. `post.getAuthor()` 에는 실제 `Member` 대신 Hibernate 가 만든 **proxy**(Member 의 하위 클래스, id 만 아는 빈 껍데기)가 들어갈 수 있습니다. proxy 의 `getName()` 처럼 실제 데이터가 필요한 메서드를 부르는 순간 `SELECT` 가 나갑니다. 이 proxy 는 2부 7단원에서 작성자를 비교할 때 다시 등장합니다.

**DTO 와 최소 공개**

엔티티를 그대로 응답하면 생기는 문제가 있습니다.

| 문제 | 예 |
|---|---|
| 민감 정보 노출 | `Member` 의 `password`, `apiKey` 까지 응답에 실림 |
| 순환 참조 | 글 → 댓글 목록 → 댓글의 글 → … JSON 변환이 끝나지 않음 |
| 내부 구조 노출 | 엔티티 필드를 바꾸면 API 응답도 바뀜 |

그래서 응답 전용 record(`PostDto`, `PostCommentDto`)를 만들고, 작성자는 객체 대신 `authorId`, `authorName` 만 담습니다.

**응답 스펙을 테스트로 고정**

MockMvc 테스트의 `jsonPath("$.authorName")` 은 응답 JSON 의 특정 필드를 검증합니다. 필드를 추가해도 테스트가 그 필드를 보지 않으면 계속 통과합니다. 스펙을 바꾸면 테스트도 함께 바꿔야 합니다.

### 요청 흐름 (008 기준)

**주고받는 메시지**

```http
GET /api/v1/posts/1
```

```http
HTTP/1.1 200
Content-Type: application/json

{"id": 1, "createDate": "...", "modifyDate": "...", "authorId": 3, "authorName": "유저1", "title": "제목 1", "content": "내용 1"}
```

**서버 안의 흐름**

```mermaid
sequenceDiagram
    participant C as Client
    participant D as DispatcherServlet
    participant PC as ApiV1PostController
    participant PS as PostService
    participant M as Member proxy
    participant DB as DB

    C->>D: GET /api/v1/posts/1
    D->>PC: getItem(1)
    PC->>PS: findById(1)
    PS->>DB: SELECT post
    DB-->>PS: post 행 (author_id = 3)
    PS-->>PC: post (author 는 아직 proxy)
    Note over PC: new PostDto(post)
    PC->>M: getId()
    M-->>PC: 3 (proxy 가 이미 아는 값, SELECT 없음)
    PC->>M: getName()
    M->>DB: SELECT member (이때 처음 조회)
    DB-->>M: 회원 행
    M-->>PC: "유저1"
    PC-->>D: PostDto
    D-->>C: 200, Jackson 이 PostDto 를 JSON 으로 변환
```

`getItem` 은 `RsData` 가 아니라 `PostDto` 를 반환하므로 `ResponseAspect` 가 적용되지 않고 기본 status 200 이 나갑니다.

### 다른 선택지

| 선택 | 이 프로젝트 | 다른 방식 |
|---|---|---|
| 작성자 로딩 | `LAZY`: 필요할 때만 조회 | `EAGER`: 글 조회 때마다 작성자도 조회. 쓰지 않을 때도 조회해서 낭비가 생기기 쉬움 |
| 응답 속 작성자 | `authorId`, `authorName` 평평하게 | `author: { id, name }` 처럼 중첩 DTO. 필드가 많아지면 이쪽이 정리가 쉬움 |

### 자주 하는 실수

- 엔티티를 컨트롤러에서 그대로 반환하기 (위 표의 문제들).
- 응답 필드를 추가하고 테스트는 그대로 두기. 006~007 이 바로 이 상태였고, 008 에서 테스트를 보강했습니다.
- 샘플 데이터에서 글을 회원보다 먼저 만들기. 작성자로 지정할 회원이 없으므로 회원(`work1`)을 먼저 만듭니다.

### 커밋

#### 004 회원 엔티티와 샘플 회원 5명
**4강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/004) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/004)

지금까지는 회원이 없었습니다. `Member` 엔티티와 `MemberRepository`, `MemberService` 를 만들고, `BaseInitData` 가 글보다 먼저 회원 5명을 만들게 했습니다.

```java
@Entity
public class Member extends BaseEntity {
    private String username;
    private String password;
    private String nickname;
}
```

```java
@Transactional
public void work1() {                       // 샘플 회원
    if (memberService.count() > 0) return;
    memberService.join("user1", "1234", "유저1");
    ...
}

@Transactional
public void work2() { ... }                 // 샘플 글/댓글 (기존 work1 의 내용)
```

- `Member` 는 `BaseEntity` 를 상속해 `id`, `createDate`, `modifyDate` 를 물려받습니다.
- `MemberRepository extends JpaRepository<Member, Integer>`: 구현 없이 `save`, `count` 같은 기본 메서드를 씁니다.
- 기존 글/댓글 샘플 생성을 `work2` 로 미루고, `work1` 에서 회원을 먼저 만듭니다. 다음 커밋에서 글에 작성자를 넣으려면 회원이 먼저 있어야 하기 때문입니다.
- `count() > 0` 이면 건너뛰므로, dev 의 파일 DB 처럼 데이터가 남아 있는 경우 다시 만들지 않습니다.

**테스트** 기존 테스트 14개 모두 통과. 회원을 검증하는 테스트는 아직 없습니다.

#### 005 글/댓글에 작성자 연결
**5강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/005) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/005)

글과 댓글이 작성자를 갖게 했습니다. 작성자는 `컨트롤러 → PostService → Post/PostComment 생성자` 순서로 전달됩니다.

```java
// Post (PostComment 도 같음)
@ManyToOne(fetch = LAZY)
private Member author;

public Post(Member author, String title, String content) { ... }
public PostComment addComment(Member author, String content) { ... }
```

```java
// ApiV1PostController.write
Member actor = memberService.findByUsername("user1").get(); // 임시로 작성자를 user1로 지정
Post post = postService.write(actor, reqBody.title, reqBody.content);
```

- `@ManyToOne(fetch = LAZY)`: DB 에는 `author_id` 외래키만 저장되고, 작성자는 실제로 쓸 때 조회합니다.
- `PostService.write`, `writeComment` 는 작성자를 받아 넘기기만 합니다. 작성자를 **누구로 정할지**는 호출하는 쪽(컨트롤러, `BaseInitData`)이 정합니다.
- `actor` 는 "지금 요청을 보낸 사람"이라는 뜻입니다. 아직 누가 보냈는지 알 방법이 없어서 user1 로 고정했습니다. 이 줄은 글은 009, 댓글은 034 에서 바뀝니다.
- `MemberRepository.findByUsername`: 메서드 이름만으로 `where username = ?` 쿼리가 만들어집니다.
- 샘플 데이터: 글 1·2 는 user1, 글 3 은 user2, 댓글 1-1·1-2 는 user1, 1-3 은 user2, 2-1·2-2 는 user3 이 작성자입니다. 2부의 인가 테스트가 이 배치를 씁니다.

**테스트** 기존 테스트 14개 모두 통과.

#### 006 글 응답에 작성자 정보 추가
**6강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/006) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/006)

글 응답에 작성자가 보이지 않았습니다. `PostDto` 에 작성자 id 와 이름을 추가했습니다.

```java
public PostDto(Post post) {
    this(
            post.getId(), post.getCreateDate(), post.getModifyDate(),
            post.getAuthor().getId(),
            post.getAuthor().getName(),
            post.getTitle(), post.getContent()
    );
}
```

- `Member` 객체를 통째로 넣지 않고 `authorId`, `authorName` 두 값만 꺼냅니다. `Member` 에는 password 가 있습니다.
- `Member.getName()` 을 새로 만들어 `nickname` 을 돌려줍니다. 응답에서 "이름"으로 무엇을 보여 줄지는 `Member` 가 정합니다.

**테스트** 기존 테스트 14개 모두 통과. 테스트가 새 필드를 보지 않아서 통과한 것입니다(008 에서 보강).

#### 007 댓글 응답에 작성자와 글 번호 추가
**6강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/007) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/007)

`PostCommentDto` 에 `authorId`, `authorName`, `postId` 를 추가했습니다.

```java
postComment.getAuthor().getId(),
postComment.getAuthor().getName(),
postComment.getPost().getId(),
```

- 댓글만 따로 조회해도 누가 어느 글에 쓴 댓글인지 알 수 있습니다.
- `Post` 를 통째로 넣으면 글 → 댓글 목록 → 각 댓글의 글 → … 로 응답이 끝없이 커질 수 있어 id 만 담습니다.

**테스트** 기존 테스트 14개 모두 통과. 006 과 마찬가지로 새 필드는 아직 검증하지 않습니다.

#### 008 테스트에 작성자 필드 검증 추가
**7~8강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/008) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/008)

006~007 에서 응답에 필드가 늘었는데 테스트는 그대로였습니다. 글·댓글의 작성, 단건 조회, 다건 조회 테스트에 새 필드 검증을 추가했습니다. 코드는 바꾸지 않았습니다.

```java
.andExpect(jsonPath("$.authorId").value(post.getAuthor().getId()))
.andExpect(jsonPath("$.authorName").value(post.getAuthor().getName()))
...
.andExpect(jsonPath("$[%d].authorId".formatted(i)).value(post.getAuthor().getId()))   // 다건 조회
```

- 단건 조회는 응답이 `PostDto` 자체라서 `$.authorId`, 작성은 `RsData` 에 담겨서 `$.data.authorId`, 다건 조회는 배열이라 `$[i].authorId` 로 경로가 다릅니다.
- 기대값을 숫자로 적지 않고 DB 에서 꺼낸 엔티티(`post.getAuthor().getId()`)로 비교합니다. 샘플 데이터가 바뀌어도 테스트가 맞게 유지됩니다.

**테스트** 14개 모두 통과. 이제 작성자 필드가 빠지거나 값이 틀리면 테스트가 실패합니다.

### 복습 질문

<details>
<summary><code>post.getAuthor()</code> 를 호출하는 순간 회원 SELECT 가 나가나?</summary>

아닙니다. `getAuthor()` 는 proxy 를 돌려줄 뿐이고, `getName()` 처럼 proxy 가 모르는 데이터를 꺼낼 때 SELECT 가 나갑니다. 단, 같은 Persistence Context 에 그 회원이 이미 로딩되어 있으면 proxy 대신 그 엔티티가 바로 들어갑니다.
</details>

<details>
<summary>006 에서 응답에 필드를 추가했는데 테스트가 왜 깨지지 않았나?</summary>

기존 테스트가 새 필드를 검증하지 않았기 때문입니다. 필드가 추가되는 것은 기존 검증과 충돌하지 않습니다.
</details>

---

## 3. 요청자 식별과 실패 응답 (400, 401)

### 이 단원의 문제

서버는 요청을 누가 보냈는지 스스로 알 수 없습니다. 가장 단순하게 "클라이언트가 직접 알려 주기"부터 시작해서, 어떤 문제가 생기는지 [실험] 커밋으로 확인하고 고쳐 나갑니다. 그 과정에서 실패 응답(400, 401)을 정리합니다.

### 핵심 개념

**HTTP 는 stateless**

서버는 이전 요청을 기억하지 않습니다. 그래서 인증이 필요한 **모든 요청**에 "누가 보냈는지"를 증명하는 정보(credential)가 담겨야 합니다.

**클라이언트가 보낸 값은 주장일 뿐이다**

`?username=user1` 은 "나는 user1 이다"라는 주장입니다. 서버가 확인할 방법이 없으면 누구나 user1 을 사칭할 수 있습니다(009). 비밀번호를 함께 받으면 본인만 아는 값으로 확인할 수 있습니다(012).

**입력 검증 두 가지**

| 검증 대상 | 붙이는 곳 | 실패 시 예외 |
|---|---|---|
| 요청 본문 (`@RequestBody`) | 파라미터에 `@Valid`, record 필드에 `@NotBlank` 등 | `MethodArgumentNotValidException` |
| 쿼리 파라미터 같은 메서드 파라미터 | 컨트롤러 클래스에 `@Validated`, 파라미터에 `@NotBlank` 등 | `ConstraintViolationException` |

예외 종류는 다르지만 클라이언트 입장에서는 둘 다 "요청이 잘못됐다"이므로 같은 형식(400 `400-1` `필드-제약-메시지`)으로 응답합니다.

**status code 의 의미**

| status | 의미 | 이 단원의 예 |
|---|---|---|
| 400 Bad Request | 요청 형식이 잘못됨 | username 파라미터 누락 |
| 401 Unauthorized | 요청자를 확인할 수 없음 (인증 실패) | 없는 회원, 틀린 비밀번호 |
| 404 Not Found | 대상 자원이 없음 | 없는 글 번호 |
| 500 Internal Server Error | 서버가 처리하지 못한 오류 | 처리되지 않은 예외 |

500 은 "서버 버그"라는 뜻이므로, 클라이언트 잘못으로 생기는 실패가 500 으로 나가면 안 됩니다.

**`ServiceException`**

```java
throw new ServiceException("401-2", "비밀번호가 일치하지 않습니다.");
```

resultCode 와 메시지를 담은 예외입니다. 실패 원인마다 예외 클래스를 만들지 않고, 하나의 예외에 resultCode 로 원인을 구분합니다. `GlobalExceptionHandler` 가 받아 `RsData` 로 응답하고 status 를 resultCode 앞자리로 설정합니다.

### 요청 흐름 (014 기준)

**주고받는 메시지**

```http
POST /api/v1/posts?username=user1&password=wrong
Content-Type: application/json

{"title": "제목", "content": "내용"}
```

```http
HTTP/1.1 401
Content-Type: application/json

{"resultCode": "401-2", "msg": "비밀번호가 일치하지 않습니다.", "data": null}
```

**서버 안의 흐름**

```mermaid
sequenceDiagram
    participant C as Client
    participant D as DispatcherServlet
    participant V as @Validated 메서드 검증
    participant PC as ApiV1PostController
    participant MS as MemberService
    participant H as GlobalExceptionHandler

    C->>D: POST /api/v1/posts?username=...&password=...
    D->>V: write(reqBody, username, password)
    alt username 이 비어 있음
        V-->>H: ConstraintViolationException
        H-->>C: 400 400-1 username-NotBlank-...
    else 검증 통과
        V->>PC: write(...)
        PC->>MS: findByUsername(username)
        alt 회원 없음
            PC-->>H: ServiceException 401-1
            H-->>C: 401 401-1
        else 비밀번호 다름
            PC-->>H: ServiceException 401-2
            H-->>C: 401 401-2
        else 확인 성공
            PC-->>C: 201 201-1
        end
    end
```

파라미터 검증은 컨트롤러 메서드 본문이 실행되기 **전에** 일어납니다. 인증 실패는 메서드 본문 안에서 `ServiceException` 으로 던져지고, 둘 다 `GlobalExceptionHandler` 에서 `RsData` 로 바뀝니다.

### 다른 선택지

| 선택 | 이 프로젝트 | 다른 방식 |
|---|---|---|
| 실패 예외 | `ServiceException` 하나 + resultCode | 원인별 예외 클래스(`UnauthorizedException` 등). 타입으로 구분되지만 클래스가 늘어남 |
| 로그인 실패 메시지 | 없는 회원(401-1)과 틀린 비밀번호(401-2)를 구분 | "아이디 또는 비밀번호가 올바르지 않습니다." 하나로 통합. 어떤 아이디가 가입되어 있는지 외부에 드러나지 않음 |

### 자주 하는 실수

- 비밀번호를 URL 쿼리로 보내기. URL 은 서버 접근 로그와 브라우저 기록에 남습니다. (1부에서는 흐름을 보여 주려고 이렇게 했고, 2부에서 header 로 옮깁니다.)
- 예상 가능한 실패를 처리하지 않고 두기. `IllegalArgumentException` 처럼 처리되지 않은 예외는 500 으로 나갑니다(012).

### 커밋

#### 009 [실험] 글 작성 시 username 으로 작성자 지정 — 사칭 가능
**9강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/009) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/009)

글 작성자가 user1 고정이었습니다. 이제 요청에 담긴 `username` 의 회원을 작성자로 씁니다.

```java
@RestController
@Validated
public class ApiV1PostController {
    ...
    public RsData<PostDto> write(
            @RequestBody @Valid PostWriteReqBody reqBody,
            @NotBlank @Size(min = 2, max = 30) String username
    ) {
        Member actor = memberService.findByUsername(username).get();
```

- `String username` 에는 어노테이션이 없지만, 단순 타입 파라미터라 스프링이 쿼리 파라미터 `?username=` 에서 값을 채웁니다.
- 파라미터의 `@NotBlank`, `@Size` 는 클래스에 `@Validated` 가 있어야 검사됩니다.
- 이 커밋은 문제를 드러내려는 [실험]입니다. 서버를 띄워 확인한 결과는 다음과 같습니다.

| 요청 | 결과 |
|---|---|
| user2 가 `username=user1` 로 작성 | 201, 작성자 "유저1" — **사칭 성공** |
| `username` 없이 작성 | 500 (검증 예외를 처리하는 곳이 없음) |
| 없는 `username` 으로 작성 | 404 (`Optional.get()` 의 `NoSuchElementException`) |

**테스트** 글 작성 테스트의 요청 주소에 `?username=user1` 을 붙였습니다. 14개 모두 통과.

#### 010 🔴 username 없이 글 작성하면 400 — 테스트
**9강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/010) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/010)

009 에서 `username` 없이 작성하면 500 이었습니다. 이것이 400 이어야 한다는 테스트를 먼저 추가했습니다.

**테스트** `글 작성, without username`: `username` 없이 작성 → 400 `400-1` `username-NotBlank-must not be blank`. 실패합니다(`ConstraintViolationException` 을 처리하는 곳이 없음).

#### 011 🟢 요청 파라미터 검증 실패를 400 으로 응답
**9강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/011) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/011)

`GlobalExceptionHandler` 에 `ConstraintViolationException` 처리를 추가했습니다.

```java
@ExceptionHandler(ConstraintViolationException.class)
public ResponseEntity<RsData<Void>> handle(ConstraintViolationException ex) {
    String message = ex.getConstraintViolations()
            .stream()
            .map(violation -> {
                String field = violation.getPropertyPath().toString().split("\\.", 2)[1];
                String[] messageTemplateBits = violation.getMessageTemplate()
                        .split("\\.");
                String code = messageTemplateBits[messageTemplateBits.length - 2];
                String _message = violation.getMessage();

                return "%s-%s-%s".formatted(field, code, _message);
            })
            .sorted(Comparator.comparing(String::toString))
            .collect(Collectors.joining("\n"));

    return new ResponseEntity<>(
            new RsData<>("400-1", message),
            BAD_REQUEST
    );
}
```

- `getPropertyPath()` 는 `write.username` 처럼 `메서드명.파라미터명` 이라 앞부분을 잘라 `username` 만 남깁니다.
- `getMessageTemplate()` 은 `{jakarta.validation.constraints.NotBlank.message}` 형태라, 뒤에서 두 번째 조각이 제약 이름(`NotBlank`)입니다.
- 결과는 본문 검증 실패와 같은 `필드-제약-메시지` 형식이 됩니다. 여러 개면 정렬해서 줄바꿈으로 잇습니다.

**테스트** 010 의 테스트가 통과합니다. 전체 15개 통과.

#### 012 [실험] 비밀번호 확인 추가 — 실패 응답이 제각각
**10강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/012) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/012)

username 만으로는 사칭할 수 있었습니다. `password` 도 받아 회원의 비밀번호와 비교합니다.

```java
@NotBlank @Size(min = 2, max = 30) String password
...
Member actor = memberService.findByUsername(username).get();
if (!actor.getPassword().equals(password)) throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
```

- 다른 회원의 username 은 알아도 비밀번호는 모르므로 사칭이 어려워집니다.
- 대신 실패 응답을 보면 문제가 있습니다. 서버를 띄워 확인한 결과입니다.

| 요청 | 결과 |
|---|---|
| user1 / 1234 | 201 |
| user1 / 틀린 비밀번호 | **500** (`IllegalArgumentException` 을 처리하는 곳이 없음) |
| 없는 username | **404** (`Optional.get()`) |

둘 다 "인증 실패"인데 status 도 응답 형식도 다릅니다.

**테스트** 글 작성 테스트들의 요청 주소에 `password=1234` 를 붙였습니다. 15개 모두 통과.

#### 013 🔴 인증 실패는 401 로 통일 — 테스트
**11강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/013) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/013)

012 의 제각각인 실패 응답을 401 로 맞춘다는 목표를 테스트로 먼저 적었습니다.

**테스트**
- 없는 username 으로 작성 → 401 `401-1` `존재하지 않는 회원입니다.` (지금은 404)
- 틀린 비밀번호로 작성 → 401 `401-2` `비밀번호가 일치하지 않습니다.` (지금은 처리되지 않은 예외)

둘 다 실패합니다.

#### 014 🟢 ServiceException 으로 인증 실패 응답 통일
**11~12강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/014) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/014)

인증 실패를 `ServiceException` 하나로 던지고, `GlobalExceptionHandler` 가 resultCode 대로 응답하게 했습니다.

```java
// ApiV1PostController.write
Member actor = memberService.findByUsername(username)
        .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 회원입니다."));
if (!actor.getPassword().equals(password))
        throw new ServiceException("401-2", "비밀번호가 일치하지 않습니다.");
```

```java
// GlobalExceptionHandler
@ExceptionHandler(ServiceException.class)
public RsData<Void> handle(ServiceException ex, HttpServletResponse response) {
    RsData<Void> rsData = ex.getRsData();
    response.setStatus(rsData.statusCode());
    return rsData;
}
```

- `.get()` 대신 `.orElseThrow(...)`: 회원이 없을 때 404 대신 원하는 예외를 던집니다.
- `ServiceException` 은 `resultCode`, `msg` 를 들고 있다가 `getRsData()` 로 응답 본문을 만듭니다.
- 예외 처리 메서드에는 `ResponseAspect` 가 적용되지 않으므로 `response.setStatus(...)` 로 status 를 직접 정합니다.
- 이 메서드는 `ResponseEntity` 가 아니라 `RsData` 를 그대로 반환합니다. 반환값을 JSON 본문으로 쓰도록 클래스의 `@ControllerAdvice` 를 `@RestControllerAdvice` 로 바꿨습니다.

**테스트** 013 의 테스트 2개가 통과합니다. 전체 17개 통과.

### 복습 질문

<details>
<summary>username 만 받으면 왜 사칭이 가능한가?</summary>

username 은 공개된 값이고, 서버는 요청에 담긴 값이 진짜 그 사람이 보낸 것인지 확인할 방법이 없기 때문입니다. 본인만 아는 값(비밀번호, API key)을 함께 확인해야 합니다.
</details>

<details>
<summary>쿼리 파라미터 검증 실패와 요청 본문 검증 실패는 각각 어떤 예외가 나나?</summary>

쿼리 파라미터(`@Validated` 클래스의 메서드 파라미터)는 `ConstraintViolationException`, 요청 본문(`@RequestBody @Valid`)은 `MethodArgumentNotValidException` 입니다.
</details>

<details>
<summary>401-1 과 401-2 를 나누면 어떤 정보가 밖으로 드러나나?</summary>

어떤 username 이 가입되어 있는지 드러납니다. 401-1 이 나오면 없는 아이디, 401-2 가 나오면 있는 아이디라는 뜻이기 때문입니다.
</details>

---

## 4. API key 인증

### 이 단원의 문제

username/password 방식은 요청마다 비밀번호가 네트워크로 오가고, 클라이언트도 비밀번호를 저장하고 있어야 합니다. 비밀번호는 다른 서비스에서도 쓰고 있을 수 있어 유출되면 피해가 큽니다. 비밀번호 대신 보낼 값을 만듭니다.

### 핵심 개념

**API key**

회원마다 발급하는 무작위 문자열입니다. 요청에 API key 만 담으면 서버가 그 key 를 가진 회원을 찾아 요청자로 인정합니다.

```java
public Member(String username, String password, String nickname) {
    ...
    this.apiKey = UUID.randomUUID().toString();   // 예: 3f2b8c1e-...
}
```

**UUID**

`UUID.randomUUID()` 는 무작위 값으로 만든 128비트 식별자(version 4)입니다. 경우의 수가 매우 커서 다른 회원의 key 를 추측하기 어렵습니다.

**unique 제약**

`@Column(unique = true)` 를 붙이면 DB 에 unique 제약이 생깁니다. API key 로 회원을 찾으려면 key 하나에 회원이 하나여야 하므로 DB 수준에서 중복을 막습니다.

**길이 검증으로 미리 거르기**

```java
@NotBlank @Size(min = 30, max = 50) String apiKey
```

UUID 는 36자입니다. 길이가 명백히 맞지 않는 값은 DB 조회 전에 400 으로 거릅니다.

**비밀번호와 API key 비교**

| | 비밀번호 | API key |
|---|---|---|
| 누가 정하나 | 사람 | 서버 (무작위) |
| 다른 서비스와 겹칠 수 있나 | 있음 (재사용) | 없음 |
| 유출 시 피해 | 다른 서비스까지 번질 수 있음 | 이 서비스에 한정 |
| 탈취 가능성 | 요청에 담기면 똑같이 탈취될 수 있음 | 같음 |

API key 라서 탈취가 어려워지는 것은 아닙니다. 유출됐을 때 피해 범위가 작아질 뿐입니다.

### 요청 흐름 (017 기준)

**주고받는 메시지**

```http
POST /api/v1/posts?apiKey=00000000-0000-0000-0000-000000000000
Content-Type: application/json

{"title": "제목", "content": "내용"}
```

```http
HTTP/1.1 401
Content-Type: application/json

{"resultCode": "401-1", "msg": "존재하지 않는 apiKey 입니다.", "data": null}
```

**서버 안의 흐름**

```mermaid
sequenceDiagram
    participant C as Client
    participant D as DispatcherServlet
    participant V as @Validated 메서드 검증
    participant PC as ApiV1PostController
    participant MS as MemberService
    participant H as GlobalExceptionHandler

    C->>D: POST /api/v1/posts?apiKey=...
    D->>V: write(reqBody, apiKey)
    alt apiKey 가 비었거나 길이가 30~50 밖
        V-->>H: ConstraintViolationException
        H-->>C: 400 400-1
    else 검증 통과
        V->>PC: write(...)
        PC->>MS: findByApiKey(apiKey)
        alt 그 key 를 가진 회원 없음
            PC-->>H: ServiceException 401-1
            H-->>C: 401 401-1
        else 회원 있음
            Note over PC: 그 회원을 작성자로 글 저장
            PC-->>C: 201 201-1
        end
    end
```

3단원과 흐름은 같고, 회원을 찾는 기준만 username/password 에서 API key 하나로 바뀌었습니다.

### 다른 선택지

| 방식 | 특징 |
|---|---|
| API key (이 프로젝트) | 서버는 key 와 회원만 저장. 구조가 단순 |
| 세션 | 로그인 후 서버가 상태(세션)를 저장하고 쿠키로 세션 id 를 주고받음 |
| JWT | 서명된 토큰에 회원 정보를 담음. 서버가 매번 DB 를 조회하지 않아도 됨 |

### 자주 하는 실수

- API key 를 응답 DTO 에 넣기. 회원 정보 응답에 key 가 실리면 다른 사람에게도 보입니다.
- 성공 경로만 테스트하기. 인증 검사를 빼먹어도 성공 테스트는 통과합니다(017).

### 커밋

#### 015 회원에 apiKey 추가
**13~14강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/015) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/015)

비밀번호 대신 보낼 값으로 `Member` 에 `apiKey` 를 추가했습니다. 아직 어디서도 쓰지 않습니다.

```java
@Column(unique = true)
private String username;
...
@Column(unique = true)
private String apiKey;

public Member(String username, String password, String nickname) {
    ...
    this.apiKey = UUID.randomUUID().toString();
}
```

- 회원을 만들 때 생성자에서 UUID 로 key 를 채웁니다. 샘플 회원 5명도 각자 다른 key 를 갖습니다.
- `apiKey` 로 회원 하나를 찾아야 하므로 unique 제약을 겁니다. 같은 이유로 `username` 에도 겁니다.

**테스트** 기존 테스트 17개 모두 통과.

#### 016 글 작성 인증을 apiKey 로 변경
**15강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/016) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/016)

글 작성이 username/password 대신 `apiKey` 하나로 작성자를 찾습니다.

```java
public RsData<PostDto> write(
        @RequestBody @Valid PostWriteReqBody reqBody,
        @NotBlank @Size(min = 30, max = 50) String apiKey
) {
    Member actor = memberService.findByApiKey(apiKey)
            .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 apiKey 입니다."));
```

- `MemberRepository.findByApiKey` 를 추가했습니다. `findByUsername` 과 같은 방식입니다.
- UUID 는 36자라 `@Size(min = 30, max = 50)` 로 명백히 틀린 값을 DB 조회 전에 거릅니다.
- 비밀번호 비교가 없어졌으므로 실패 원인은 "그 key 를 가진 회원이 없음" 하나뿐입니다.

**테스트**
- 글 작성 테스트가 user1 의 key 로 `?apiKey=` 를 보내도록 바꿨습니다.
- key 없이 작성 → 400 `400-1` `apiKey-NotBlank-must not be blank` 로 바꿨습니다.
- 더 이상 해당하지 않는 username/password 실패 테스트 2개는 지웠습니다.

15개 모두 통과(글 10, 댓글 5).

#### 017 잘못된 apiKey 로 글 작성 테스트 추가
**15강** · [이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/017) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/017)

016 은 성공 경로와 key 누락만 테스트했습니다. 없는 key 경로를 테스트로 추가했습니다. 코드는 바꾸지 않았습니다.

**테스트** `글 작성, with wrong apiKey`: 어떤 회원에게도 없는 `00000000-0000-0000-0000-000000000000` 으로 작성 → 401 `401-1` `존재하지 않는 apiKey 입니다.`. 길이 검증(30~50자)을 통과하는 UUID 형식이어야 401 경로까지 갑니다. 구현은 016 에 이미 있어 추가하자마자 통과합니다. 전체 16개 통과.

### 복습 질문

<details>
<summary>API key 를 쓰면 비밀번호보다 무엇이 나아지나?</summary>

비밀번호가 요청마다 오가지 않고 클라이언트에 저장되지 않습니다. key 가 유출되어도 이 서비스에 한정되고, 다른 서비스에서 재사용하는 비밀번호가 드러나지 않습니다.
</details>

<details>
<summary>017 의 잘못된 key 로 아무 문자열(예: <code>"abc"</code>)을 쓰면 무엇을 테스트하게 되나?</summary>

`@Size(min = 30)` 에 걸려 400 이 나오므로, "없는 key 면 401" 이라는 원래 의도를 테스트하지 못합니다.
</details>

---

## 1부 정리

**16~17강** · [018 이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/018) · [018 변경 내용](https://github.com/tbafe26/p-14182-2/commit/018) — README 에 "인증 방법"과 "문제 추적" 표를 정리한 커밋입니다. 코드 변경은 없습니다 (테스트 16개 통과).

- HTTP 는 stateless 라서 모든 요청에 요청자를 증명하는 정보가 담겨야 합니다.
- username 만으로는 사칭할 수 있고(009), 비밀번호를 함께 보내면 사칭은 막지만 비밀번호가 요청마다 오갑니다(012).
- 인증 실패는 원인과 관계없이 401 과 `RsData` 형식으로 통일했습니다(014).
- 회원마다 무작위 API key 를 발급해 비밀번호 대신 보냅니다(015~016).

**2부로 넘어가는 문제**

| 문제 | 2부에서 |
|---|---|
| API key 를 DB 에서 직접 찾아 써야 한다 | 5단원: 로그인하면 API key 를 발급 |
| API key 가 URL 에 드러난다 | 6단원: Authorization header 로 전달 |
| 글 수정·삭제, 댓글 작성은 인증이 없다 | 7단원: 모든 쓰기 API 에 인증·인가 |
