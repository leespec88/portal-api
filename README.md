# portal-api

기업용 보안 포털 REST API 서버.

## 요구 사항
- Java 21
- Docker (로컬 PostgreSQL, Testcontainers)

## 환경 변수
| 이름 | 설명 | local 프로필 기본값 |
|---|---|---|
| `DB_URL` | JDBC URL | `jdbc:postgresql://localhost:5432/portal` |
| `DB_USERNAME` | DB 사용자 | `portal` |
| `DB_PASSWORD` | DB 비밀번호 | 없음 (필수) |
| `SLACK_WEBHOOK_URL` | Claude Code Slack 알림용 webhook URL. 프로젝트 루트 `.env`에 설정 | 없음 (선택) |

## 실행
```bash
export DB_PASSWORD='<로컬 비밀번호>'
docker compose up -d
./gradlew bootRun --args='--spring.profiles.active=local'
```

- Health: http://localhost:8080/api/v1/health
- Swagger UI: http://localhost:8080/swagger-ui.html (`local` 프로필에서만 활성)

`DB_PASSWORD`는 DB 볼륨을 처음 만들 때 적용된다. 이후에 값을 바꾸면 기존 볼륨에는 반영되지 않는다.

## 빌드와 테스트
```bash
./gradlew build
./gradlew test
```
