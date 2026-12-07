# 1부. API KEY 인증

[← README](../README.md) · **1부**

## 요약

| 태그 | 강의 | 내용 | 핵심 개념 |
|---|---|---|---|
| [`002`](https://github.com/tbafe26/p-14182-2/commit/002) | 1강 | 스프링부트 프로젝트 생성 | Spring Initializr, Gradle 래퍼 |

## 단계별 상세

#### 002 스프링부트 프로젝트 생성
[이 시점의 코드](https://github.com/tbafe26/p-14182-2/tree/002) · [변경 내용](https://github.com/tbafe26/p-14182-2/commit/002)

**무엇을** Spring Boot 4.2.0, Java 25, Gradle(Kotlin DSL) 프로젝트를 만들었습니다. 의존성은 Web MVC, Lombok, DevTools 입니다.

**왜** 이후 모든 단계가 이 뼈대 위에 쌓입니다. 래퍼(`gradlew`)가 들어 있어 Gradle 을 따로 설치하지 않아도 같은 버전으로 빌드됩니다.

**확인** `./gradlew test` 통과 (테스트 1개).
