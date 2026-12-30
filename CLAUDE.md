# Project: 보안 포털 백엔드

## 1. 프로젝트 개요
- 기업용 보안 포털의 REST API 서버다.
- 주요 도메인: 회원(member), 인증(auth), 권한(role), 감사 로그(audit)
- 프론트엔드(React + Next.js)는 별도 저장소이며, 이 서버는 JSON API만 제공한다.

## 2. 기술 스택
- Java 21
- Spring Boot 4.1.x
- Spring Framework 7 (Spring Boot 4.1이 포함)
- Spring Security, Spring Data JPA
- PostgreSQL 16
- Flyway (스키마 마이그레이션)
- springdoc-openapi (API 문서 자동화)
- 테스트: JUnit 6, Mockito, Testcontainers

> 실제 버전은 `build.gradle`과 맞춰서 확인한 뒤 사용한다.

## 3. 아키텍처
- 기능(도메인) 단위 패키지 구조를 따른다.
  - `com.example.portal.{domain}.{controller | service | repository | domain | dto}`
  - 공통 설정은 `com.example.portal.global`에 둔다.
- 계층 흐름: `controller → service → repository → domain(Entity)`
- Controller는 DTO만 주고받으며, Entity를 직접 반환하지 않는다.
- 비즈니스 로직은 Service에 두고, Controller와 Entity에 로직을 넣지 않는다.
- 트랜잭션은 Service 메서드에 선언하고, 조회 메서드는 `@Transactional(readOnly = true)`를 사용한다.

## 4. 빌드 및 실행 명령
- 빌드: `./gradlew build`
- 전체 테스트: `./gradlew test`
- 단일 테스트: `./gradlew test --tests "패키지명.클래스명"`
- 로컬 실행: `./gradlew bootRun --args='--spring.profiles.active=local'`
- 로컬 PostgreSQL: `docker compose up -d`

## 5. 데이터베이스 규칙
- 스키마 변경은 반드시 Flyway 마이그레이션 파일로 한다.
  - 경로: `src/main/resources/db/migration/V{번호}__{설명}.sql`
- 이미 적용된 마이그레이션 파일은 수정하지 않는다. 변경이 필요하면 새 버전 파일을 추가한다.
- 테이블명은 `tb_` 접두사를 붙인다(예: `tb_members`). Flyway가 관리하는 `flyway_schema_history`는 예외다.
- `spring.jpa.hibernate.ddl-auto`는 `validate`를 유지한다. `update`, `create`는 사용하지 않는다.
- Entity 연관관계의 지연 로딩은 Service 계층 안에서 끝낸다. `open-in-view`는 `false`를 유지한다.
- N+1 문제는 QueryDSL 또는 `fetch join`으로 해결하고, 쿼리 수는 테스트에서 확인한다.

## 6. API 규칙
- 모든 응답은 `ApiResponse<T>` 공통 래퍼로 통일한다.
- 에러는 `GlobalExceptionHandler`(`@RestControllerAdvice`)에서 일괄 처리하고, 에러 응답 형식은 `ErrorResponse`로 통일한다.
- URL은 `/api/v1/{resource}` 형식을 따른다.
- 요청 검증은 `@Valid`와 Bean Validation 어노테이션을 사용한다.
- API 변경 시 springdoc 명세가 자동으로 맞는지 확인한다.

## 7. 보안 규칙
- 인증·인가 설정은 `SecurityConfig`에서만 변경한다.
- 비밀번호는 `PasswordEncoder`(BCrypt)로만 처리한다.
- 설정 파일(`application*.yml`)의 DB 비밀번호와 시크릿 값은 코드에 하드코딩하지 않는다. 환경 변수로 주입한다.
- 로그에 주민번호, 비밀번호, 토큰 등 개인정보를 남기지 않는다.
- 감사 로그(audit)는 삭제나 수정 API를 만들지 않는다.

## 8. 코딩 컨벤션
- Entity 생성은 정적 팩토리 메서드(`create`)를 사용하고, 기본 생성자는 `protected`로 둔다.
- DTO는 Java `record`로 작성한다.
- 로깅은 `@Slf4j`를 사용한다.
- 가상 스레드(`spring.threads.virtual.enabled=true`)를 사용하므로, `ThreadLocal`에 의존하는 코드는 새로 작성하지 않는다.

## 9. 테스트 규칙
- 기능 구현 시 정상 케이스와 예외 케이스를 함께 작성한다.
- Repository 테스트와 DB 연동 테스트는 Testcontainers로 실제 PostgreSQL을 사용한다. H2로 대체하지 않는다.
- 기존 테스트 코드는 명시적 요청이 없는 한 수정하지 않는다.
- 테스트 실패 시 원인을 먼저 보고하고, 테스트를 고쳐서 통과시키지 않는다.
- 테스트를 실행하지 않았다면 실행한 것처럼 보고하지 않는다.

## 10. 참조 문서 (버전 관련 작업 시 반드시 확인)
- Spring Boot 레퍼런스: https://docs.spring.io/spring-boot/
- Spring Boot 마이그레이션 가이드: https://github.com/spring-projects/spring-boot/wiki
- springdoc-openapi: https://springdoc.org

## 11. 버전 규칙
- 라이브러리를 추가하거나 버전을 정할 때는 위 공식 문서에서 호환 여부를 먼저 확인한다.
- 확인하지 못한 버전은 추측으로 적지 않고, 확인 필요 항목으로 보고한다.