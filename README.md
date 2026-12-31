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
| `JWT_SECRET` | access token 서명 키(32 byte 이상) | 없음 (필수) |
| `CORS_ALLOWED_ORIGINS` | 허용할 프론트엔드 origin(쉼표 구분) | `http://localhost:3000` |
| `BOOTSTRAP_ADMIN_EMAIL` | 최초 관리자 email. ADMIN이 없을 때만 생성 | 없음 (선택) |
| `BOOTSTRAP_ADMIN_PASSWORD` | 최초 관리자 비밀번호(10~64자 ASCII) | 없음 (선택) |

## 실행
```bash
export DB_PASSWORD='<로컬 비밀번호>'
docker compose up -d
export JWT_SECRET="$(openssl rand -base64 48)"
# 최초 1회만 설정
export BOOTSTRAP_ADMIN_EMAIL='<관리자 email>'
export BOOTSTRAP_ADMIN_PASSWORD='<관리자 비밀번호>'
./gradlew bootRun --args='--spring.profiles.active=local'
```

- Health: http://localhost:8080/api/v1/health
- Swagger UI: http://localhost:8080/swagger-ui.html (`local` 프로필에서만 활성)

`DB_PASSWORD`는 DB 볼륨을 처음 만들 때 적용된다. 이후에 값을 바꾸면 기존 볼륨에는 반영되지 않는다.

## 인증
| API | 설명 |
|---|---|
| `POST /api/v1/auth/login` | access token(15분)을 응답하고 refresh token cookie를 설정 |
| `POST /api/v1/auth/refresh` | refresh token을 교체하고 access token 재발급. `Origin` header 필수 |
| `POST /api/v1/auth/logout` | 해당 로그인의 refresh token 폐기. `Origin` header 필수 |

- access token은 `Authorization: Bearer` header로 보냅니다.
- 같은 refresh token을 두 번 사용하면 그 로그인이 전부 폐기됩니다. 프론트엔드는 갱신 요청을 하나로 합쳐야 합니다(여러 탭 포함).
- 로그인 유지 기간은 최초 로그인부터 최대 14일입니다.

## 빌드와 테스트
```bash
./gradlew build
./gradlew test
```
