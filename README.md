# p-14182-2 — 스프링부트 인증·인가

글/댓글 REST API에 회원을 붙이고, 요청한 사람이 누구인지 확인(인증)하고 그 사람이 할 수 있는 일인지 확인(인가)하는 방법을 단계별로 익히는 학습용 저장소입니다.

- 모든 커밋에는 `001`, `002` … 처럼 **순번 태그**가 붙어 있습니다.
- 커밋 메세지에는 **무엇을 / 왜 / 확인** 이 적혀 있습니다.
- 단계별 상세 기록은 파트별 문서에 있습니다.

## 목차
- [학습 흐름](#학습-흐름)
- [기술 스택과 실행 방법](#기술-스택과-실행-방법)
- [커밋 따라가는 방법](#커밋-따라가는-방법)

## 학습 흐름

| 파트 | 태그 | 무엇을 만드나 | 핵심 개념 | 상세 |
|---|---|---|---|---|
| 준비 | 001 | 저장소 준비 | 학습 기록의 틀 | - |
| 1부 | 002 ~ | API KEY 인증 | 회원, 작성자, 인증 정보 | [1부 문서](docs/part1-api-key.md) |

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
