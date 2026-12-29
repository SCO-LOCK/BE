# SCO/LOCK -BE

제작 기준과 클라이언트의 새 요청을 비교해, 제작 전에 확인할 사항과 질문 초안을 생성하는 백엔드입니다.

## 🛠️ 개발 환경

| 구분        | 기술 및 버전                               |
|:------------|:-------------------------------------------|
| Language    | Java 21                                    |
| Framework   | Spring Boot 4.1.2                          |
| Build Tool  | Gradle 9.8.2 (Wrapper)                     |
| Web         | Spring Web MVC                             |
| Persistence | Spring Data JPA                            |
| Database    | MySQL · Testcontainers MySQL (통합 테스트) |
| Migration   | Flyway (MySQL)                             |
| Auth        | Spring Security · Google OAuth2 · JWT      |
| AI          | Spring AI 2.0.2 · OpenAI                   |
| API Docs    | springdoc-openapi 3.2.0                    |
| Validation  | Spring Boot Starter Validation             |
| Library     | Lombok                                     |
| Test        | Spring Boot Test · JUnit Platform          |

## 로컬 실행

기본 프로필은 `local`, 기본 주소는 `http://localhost:8081`입니다. Java 21과 MySQL을 준비하고 터미널이나 IntelliJ 실행 구성에 환경 변수를 설정합니다. 이 프로젝트는
`.env`를 자동으로 읽지 않습니다.

| 환경 변수                                  | 용도                                                                                    |
|--------------------------------------------|-----------------------------------------------------------------------------------------|
| `DB_USERNAME`, `DB_PASSWORD`               | MySQL 접속 계정과 비밀번호                                                              |
| `LOCAL_DB_NAME`                            | 로컬 MySQL 데이터베이스 이름. 기본값은 `scolock_dev`이며 주소는 `localhost:3306`입니다. |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Google OAuth 2.0 웹 클라이언트 정보                                                     |
| `FRONTEND_BASE_URL` | 로그인 후 돌아갈 프론트엔드 주소 한 개. 로컬 기본값은 `http://localhost:5173`이며 `http://localhost:3000`으로 변경할 수 있습니다. |
| `JWT_SECRET`                               | Base64로 인코딩한 서명 키. 디코딩한 키는 최소 32바이트여야 합니다.                      |
| `OPENAI_API_KEY`                           | Spring AI 초기화 및 분석에 사용하는 키                                                  |

Google OAuth 클라이언트에 로컬 리디렉션 URI `http://localhost:8081/login/oauth2/code/google`을 등록합니다. 비밀값은 저장소에 커밋하지 않습니다.

### 데이터베이스 준비

`develop`의 V1을 적용한 DB는 기존 이력을 유지한 채 다음 버전부터 적용할 수 있습니다. **V8 적용 전에 기존 게스트 정보와 프로젝트 소유 관계를 백업하세요.** V8은 프로젝트와 하위 데이터를
유지하지만 게스트 계정과 연결 정보는 삭제합니다.
기존 프로젝트의 `owner_id`는 `NULL`로 남아 회원 계정에서 조회할 수 없습니다. 이관이 필요하면 V8 실행 전에 소유 관계를 별도로 보존하세요.

이 브랜치에서 이전에 수정한 V1이나 변경 전 V7을 적용한 로컬 DB는 체크섬이 다를 수 있습니다. 해당 DB를 보존하고 빈 DB로 시작하려면 다음과 같이 설정합니다.

```sql
CREATE DATABASE scolock_member_local CHARACTER SET utf8mb4;
```

| 환경               | 실행 명령                                                                     |
|--------------------|-------------------------------------------------------------------------------|
| Windows PowerShell | `$env:LOCAL_DB_NAME = "scolock_member_local"` 설정 후 `.\gradlew.bat bootRun` |
| macOS / Linux      | `LOCAL_DB_NAME=scolock_member_local ./gradlew bootRun`                        |

기존 데이터를 이전하려면 적용 이력과 실제 스키마를 확인하고 별도 이관 절차를 준비합니다. 체크섬만 갱신해도 테이블 구조와 데이터는 바뀌지 않습니다. 이전 소유자 ID와 회원 ID가 같다는 이유로 프로젝트를 연결하지
않습니다.

`halfthon` 프로필은 `SPRING_PROFILES_ACTIVE=halfthon`, `DB_URL`, `FRONTEND_BASE_URL`과 공통 인증 환경 변수를 사용합니다.
기본 포트는 `8081`이며 `PORT`로 변경할 수 있습니다. 이 프로필은 Flyway를 사용하지 않으므로 Spring Session 테이블을 포함한 스키마를 미리 확인합니다.

## Google 로그인과 회원 인증

브라우저에서 [Google 로그인](http://localhost:8081/oauth2/authorization/google)으로 이동합니다.
Google 인증 결과는 백엔드의 `/login/oauth2/code/google`에서 받습니다. 회원은 `provider`와 Google의 `sub`로 식별하며 이메일만으로 계정을 연결하지 않습니다.

### 프론트엔드에서 처리할 경로

백엔드는 로그인 결과에 따라 아래 세 경로 중 하나로 리디렉션합니다. 프론트엔드에서 각 페이지를 구현합니다.
`FRONTEND_BASE_URL`에는 경로, 쿼리, 프래그먼트 없이 주소 하나를 지정합니다. 리디렉션 URL에는 토큰을 포함하지 않습니다.

| 로그인 결과 | 프론트엔드 경로 | 페이지에서 할 일 |
|---|---|---|
| 신규 회원 또는 필수 동의 미완료 | `/signup/agreements` | 약관을 표시하고 사용자가 동의하면 `GET /auth/csrf` 후 `POST /auth/agreements`를 호출합니다. |
| 기존 회원 | `/auth/callback` | 백엔드가 발급한 HttpOnly 쿠키 `refreshToken`으로 `GET /auth/csrf` 후 `POST /auth/refresh`를 한 번 호출합니다. |
| Google 인증 취소·실패 또는 신규 가입 이메일 미인증 | `/login/error` | 로그인 실패를 알리고 다시 로그인할 수 있도록 안내합니다. |

### 가입과 토큰 발급

- 신규 가입은 Google 이메일 인증이 완료된 계정만 가능합니다. 가입 대기 정보는 10분간 유효합니다. 가입 페이지에서는 자동 토큰 재발급을 건너뛰고 가입 세션을 유지합니다.
- 약관 본문은 프론트엔드가 제공합니다. 게시한 약관의 버전을 서버의 `TERMS_VERSION`, `PRIVACY_VERSION`과 일치시킵니다. 두 버전의 기본값은 각각 `1.0`입니다.
- 약관 동의, 재발급, 로그아웃 전에 같은 브라우저에서 `GET /auth/csrf`를 호출합니다. 응답의 `data.headerName`을 헤더 이름으로, `data.token`을 헤더 값으로 사용합니다.
  프론트엔드와 백엔드의 출처가 다르면 CSRF 조회와 POST 요청 모두에 `credentials: "include"`를 설정합니다. 가입이 완료되면 임시 세션이 끝나므로 다음 요청에는 새 CSRF 토큰이 필요합니다.
- 로컬 CORS는 `http://localhost:5173`과 `http://localhost:3000`을 허용합니다. `halfthon`은 기본적으로 `FRONTEND_BASE_URL`을 허용합니다. 배포 시에는 HTTPS와 현재 쿠키의 `SameSite=Lax` 정책에 맞는 동일 사이트 구성을 사용합니다.

| 백엔드 요청 | 동작 |
|---|---|
| `GET /auth/csrf` | CSRF 헤더 이름과 토큰을 반환합니다. |
| `POST /auth/agreements` | JSON 본문 `{"termsAgreed":true,"privacyAgreed":true}`를 받습니다. 두 항목에 모두 동의하면 약관별 버전과 동의 시각을 기록하고 `users.verified`를 설정합니다. 가입 완료 후 액세스 토큰과 리프레시 쿠키를 발급합니다. |
| `POST /auth/refresh` | 본문 없이 호출합니다. 새 액세스 토큰을 반환하고 리프레시 쿠키를 교체합니다. |
| `GET /me` | 현재 로그인한 회원의 내부 ID를 `data`에 반환합니다. |
| `POST /auth/logout` | 현재 로그인 세션을 폐기하고 리프레시 쿠키를 삭제합니다. 다른 기기의 로그인은 유지됩니다. |

가입과 재발급 성공 응답의 `data.accessToken`을 메모리에 보관하고 회원 API에 `Authorization: Bearer <accessToken>` 헤더를 보냅니다.
액세스 토큰의 기본 유효기간은 30분이며, 재발급해도 최초 로그인 시점부터 14일인 세션 만료 시각은 유지됩니다.

프로젝트는 로그인한 회원의 `users.id`를 `projects.owner_id`에 저장합니다. 요청 사항, 제작 기준, 분석 결과도 연결된 프로젝트의 소유자만 조회하거나 변경할 수 있습니다. 인증이 유효하지
않으면 `401`, 타인 소유 또는 소유자 미지정 프로젝트를 직접 조회하면 `404`를 반환합니다.

## Flyway 마이그레이션

`local`에서는 Flyway가 `src/main/resources/db/migration`의 버전별 SQL을 적용하고 Hibernate가 `ddl-auto=validate`로 매핑을 검증합니다.

| 버전  | 내용                                                                                            |
|-------|-------------------------------------------------------------------------------------------------|
| V1    | 초기 프로젝트 및 게스트 소유 구조를 생성합니다.                                                 |
| V2    | OAuth2 로그인과 CSRF에 사용하는 Spring Session 테이블을 생성합니다.                             |
| V3    | 소셜 계정 정보를 저장하는 `users` 테이블을 생성합니다.                                          |
| V4~V5 | 회원별 약관 동의 이력과 필수 동의 완료 여부인 `users.verified`를 관리합니다.                    |
| V6    | 기기별 로그인 상태와 리프레시 토큰 해시를 저장하는 `auth_sessions`를 생성합니다.                |
| V7    | `projects.owner_id`와 회원별 조회 인덱스를 추가하고 `users.id`를 참조하는 외래 키를 설정합니다. |
| V8    | 프로젝트와 하위 데이터를 유지하면서 기존 게스트 소유 컬럼과 게스트 테이블을 제거합니다.         |

적용 이력은 `flyway_schema_history`에서 확인합니다. 이후 배포된 스키마를 변경할
때는 [Flyway 버전별 마이그레이션](https://documentation.red-gate.com/flyway/flyway-concepts/migrations/versioned-migrations) 원칙에 따라
새 버전의 SQL을 추가합니다.

## 테스트

기본 `test` 프로필은 Testcontainers로 MySQL 8.4를 시작하고 Flyway 공통 마이그레이션을 적용합니다. DB 통합 테스트에는 Docker가 필요합니다. Google과 OpenAI에는 테스트
전용 설정을 사용합니다.

- Windows PowerShell에서 `.\gradlew.bat test`를 실행합니다.
- macOS 또는 Linux에서 `./gradlew test`를 실행합니다.

### MySQL 마이그레이션 통합 테스트

로컬 MySQL에 테스트 전용 DB `scolock_flyway_test`를 만들고 `DB_USERNAME`, `DB_PASSWORD`를 설정합니다.
아래 명령은 공통 마이그레이션, Hibernate 검증, 로컬 샘플 데이터 제외, 재실행 및 JDBC 세션 저장·조회를 확인합니다.
포트 변수가 없으면 이 테스트는 건너뜁니다.

```bash
FLYWAY_TEST_MYSQL_PORT=3306 ./gradlew test --rerun --tests '*FlywayMigrationTests'
```

## 프로젝트 생성 시 파일 첨부

아래 Bash 예시의 `ACCESS_TOKEN`에는 로그인 응답에서 받은 액세스 토큰을 사용합니다.

파일을 업로드하려면 서버 실행 환경에 `S3_BUCKET`(기존 버킷 이름)과 `AWS_REGION`(버킷 리전)을 설정합니다.
AWS SDK는 기본 자격 증명 체인을 사용합니다. 로컬에서는 AWS 프로필을, 배포 환경에서는 IAM 역할을 사용할 수 있습니다.
해당 자격 증명에는 버킷의 `projects/*` 객체에 대한 `s3:PutObject`와 롤백 정리용 `s3:DeleteObject` 권한이 필요합니다.

```bash
curl http://localhost:8081/projects \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -F 'name=브랜드 광고' \
  -F 'criteriaText=영상 길이 15초' \
  -F 'file=@brief.pdf' \
  -F 'file=@reference.png'
```

`criteriaText`와 `file` 중 하나 이상을 전달합니다. 파일은 최대 10개, 합계 30MB까지 첨부할 수 있습니다.
TXT·MD·PDF는 개당 10MB, JPG·JPEG·PNG는 개당 5MB가 상한입니다. 텍스트만 보낼 때도 `multipart/form-data`로 `name`과 `criteriaText`를 전송하고 `file`
필드는 생략합니다.

TXT·MD는 UTF-8 (BOM 허용)로 읽고, 텍스트 전용 PDF는 모든 페이지에서 본문을 추출합니다. 이미지·첨부 객체가 포함된 PDF와 암호화된 PDF는 차단합니다. 문서 본문은 파일별로 임시 저장합니다.
JPG·JPEG·PNG는 실제 형식과 디코딩 가능 여부를 검사하며, 디코딩 메모리를 제한하기 위해 최대 2,400만 픽셀까지 처리합니다. 첨부 하나라도 검증에 실패하면 프로젝트 생성과 파일 업로드를 중단합니다.

## 프로젝트 AI 제작 기준 추출

`POST /projects/{projectId}/criteria/extractions`를 본문 없이 호출하면 서버가 최신 제작 기준 초안의 추출 작업을 접수합니다. HTTP 202 응답의
`data.extractionRunId`는 별도 상태·결과 조회에 사용할 ID입니다. 같은 제출을 재전송할 때는 선택 헤더 `Idempotency-Key`를 재사용하고, 실패 후 수동 재시도에는 새 키를 사용합니다.

작업은 원문, TXT·MD·PDF의 전체 추출 텍스트, JPG·PNG 이미지 콘텐츠를 사용합니다. 처리 예산의 기본값은 원문과 문서 합계 UTF-8 48,000바이트 및 이미지 4장입니다. 배포 환경에서
`app.criteria.max-text-bytes`, `app.criteria.max-images`, `app.criteria.timeout`으로 조정할 수 있습니다.

후보를 모두 저장하면 제작 기준은 검토 가능한 초안 상태가 됩니다. 추출 성공·실패와 관계없이 최초 입력 텍스트, 첨부파일, 문서에서 추출한 텍스트를 보존합니다. AI 작업은 회원당 한 번에 한 건만 실행할 수
있습니다. 같은 회원의 여러 기기에 동일한 제한이 적용됩니다.

## Swagger API 문서

현재 보안 설정에서는 Swagger UI와 OpenAPI JSON 요청에도 Bearer 인증이 필요합니다.

- `springdoc-openapi-starter-webmvc-ui:3.2.0`을 사용합니다.
- 애플리케이션 실행 후 Swagger UI: http://localhost:8081/swagger-ui.html
- OpenAPI JSON: http://localhost:8081/v3/api-docs
- `@RestController`에 추가한 API는 자동으로 문서화됩니다.
- API 설명은 `@Operation`, 컨트롤러 그룹 이름은 `@Tag`, DTO 필드 설명은 `@Schema`로 추가할 수 있습니다.

## 커밋 메시지

- feat:      새로운 기능 구현
- fix:       버그, 오류 해결
- chore:     src 또는 test 파일을 수정하지 않는 기타 변경 사항, 자잘한 수정 (새로운 파일 생성, 파일 이동, 이름 변경 등 )
- refactor:  버그 수정이나 기능 추가가 없는 코드 변경 (코드 구조 변경 등의 리팩토링 )
- build:     빌드 시스템 또는 외부에 영향을 미치는 변경 사항 종속성 (라이브러리 추가 등 )
- perf:      성능을 향상 시키기 위한 코드 변경
- test:      테스트 추가 또는 이전 테스트 수정
- docs:      README나 WIKI 등의 문서 개정
- revert:    이전 커밋을 되돌리는 경우
- merge:     다른브렌치를 merge하는 경우
- init :     Initial commit을 하는 경우

## AI 요청 점검

1. `POST /projects/{projectId}/requests`에 `{"requestText":"새 클라이언트 요청 원문"}`을 보내 원문을 저장합니다.
2. 응답의 `data.id`를 요청 ID로 사용해 `POST /projects/{projectId}/requests/{requestId}/analyses`를 호출합니다. 본문은 없습니다.
3. 이 API는 분석 기록을 `PENDING`으로 저장하고 **HTTP 202**와 `analysisId`로 접수 응답을 반환합니다. 해당 프로젝트에서 `criteria_versions.version_no`가 가장
   높은 기준과 저장된 요청을 사용하는 AI 분석은 별도 스레드에서 실행합니다. 워커가 실행을 시작하면 DB 상태를 `PROCESSING`으로 변경하고 `started_at`을 기록합니다.

```json
{
  "code": "COMMON202",
  "message": "요청이 접수되었습니다.",
  "data": {
    "analysisId": 1
  }
}
```

- 생성 응답의 `data`는 `analysisId`만 포함합니다. `GET /analyses/{analysisId}`로 현재 상태를 조회하며, `COMPLETED` 상태일 때 상세 결과를 반환합니다. 실패 시
  공개용 오류 코드와 메시지를 반환합니다.
- 저장되는 결과 유형은 `MISSING_INFO`, `AMBIGUOUS`, `BASELINE_CHANGE`, `TECH_CHECK`이며, 요청 원문 인용 필드는 `request_excerpt`입니다.
- 확인사항은 최대 3개입니다. 기존 기준과 직접 충돌하거나 변경 가능성이 큰 내용 → 필수 정보 누락 → 모호한 표현 → 기술 확인 순으로 판단하고 선택합니다.
  확인 없이 진행하면 실제 방향 오류나 재작업 가능성이 있는 내용만 포함하며, 사소한 확인사항과 중복은 제외합니다. 3개를 억지로 채우지 않습니다.
  AI 출력 스키마와 서버 검증에 모두 개수 제한을 적용하며, 초과 응답은 `AI_INVALID_RESPONSE`로 처리합니다.
- 확인사항이 없는 경우 DB 상태를 `COMPLETED`로 변경하고 빈 `findings`를 저장합니다. 입력 정보 부족 자체는 시스템 오류가 아닙니다.
- AI 실패 시 DB 상태를 `FAILED`로 변경하고 오류 코드 (`AI_API_ERROR`, `AI_TIMEOUT`, `AI_INVALID_RESPONSE`)와 메시지를 저장합니다. 그 외 처리 오류는
  `ANALYSIS_ERROR`로 저장합니다. 접수 응답은 분석 성공을 의미하지 않습니다.
- 작업 큐가 가득 차 접수하지 못하면 해당 분석을 `FAILED`, 오류 코드 `ANALYSIS_UNAVAILABLE`로 저장하고 HTTP 503을 반환합니다.
- 실패해도 요청 원문은 보존되며 같은 POST를 다시 호출하면 새 분석 기록으로 재시도합니다. 같은 요청에 대기·진행 중인 분석이 있으면 HTTP 409 (`ANALYSIS409`), 완료된 분석이 있으면 HTTP
  409 (`ANALYSIS409_COMPLETED`)를 반환합니다. 완료된 분석이 있으면 제작 기준이 변경되거나 실패 이력이 있어도 재분석하지 않습니다.
- 분석을 기다리는 동안 DB 트랜잭션을 열어 두지 않습니다. 서버가 강제 종료되어 `PENDING` 또는 `PROCESSING` 기록이 남은 경우에는 해당 기록을 운영자가 실패 처리한 뒤 재시도해야 합니다.
- 결과 전체는 `request_analysis_runs.result_json`에 저장하고, `findings`의 각 항목은 같은 트랜잭션에서 `request_analysis_items`에 저장합니다.
  각 항목은 `request_analysis_run_id`로 분석과 연결되며, `item_order`는 위 우선순위로 정렬한 뒤 1부터 부여합니다. 같은 유형 안에서는 AI의 판단 순서를 유지합니다.
  `title`, `request_excerpt`, `reason`, `suggested_question`은 그대로 저장하고, `type`은 `classification`,
  `existing_baseline`은 `criteria_evidence`에 저장합니다. 빈 `findings`는 항목을 생성하지 않고 분석을 완료합니다.
- UI의 Loading/CTA 비활성화, 질문 복사, 화면 이동은 프런트엔드에서 처리합니다. 파일 첨부는 하프톤 제외 조건에 따라 포함하지 않습니다.
- 분석 실행과 결과 조회에는 프로젝트 소유자의 유효한 액세스 토큰이 필요합니다.

실행 환경 변수:

| 변수                  | 설명                                                                      |
|-----------------------|---------------------------------------------------------------------------|
| `OPENAI_API_KEY`      | OpenAI API 키 (필수)                                                      |
| `OPENAI_MODEL`        | 분석에 사용할 모델. 기본값 `gpt-4o-mini`                                  |
| `AI_ANALYSIS_TIMEOUT` | 워커의 AI 호출 제한 시간. 기본값 `60s`. HTTP 접수 응답의 대기 시간이 아님 |

`OPENAI_MODEL`은 YAML의 `spring.ai.openai.chat.model`에 연결되며, Spring AI와 분석 클라이언트가 같은 설정을 사용합니다.

응답 형식은 [OpenAI Structured Outputs](https://developers.openai.com/api/docs/guides/structured-outputs)를 사용하며 필수 값, 유형, 원문
인용과 완료 여부를 추가 검증합니다. 비용·책임·작업시간·크레딧·범위 내/외를 확정하지 않도록 시스템 프롬프트를 구성했습니다. 이는 모델에 대한 지시이므로 생성된 질문과 근거는 제작자가 확인해야 합니다. 자동 발송
기능은 없습니다.

테스트에서는 AI를 대체하여 실제 API 호출과 과금 없이 성공, 빈 결과, 응답 형식 오류, 시간초과, 접근 권한, 중복 실행, 재시도를 검증합니다.

## 하프톤 API 테스트 초기 데이터

`local`에서는 Flyway가 `src/main/resources/db/local/R__halfthon_seed.sql`을 최초 실행 시와 파일 내용이 변경될 때 적용합니다.
기존 `halfthon` 프로필은 같은 파일을 Spring SQL 초기화로 실행합니다. 공통 마이그레이션에는 샘플 데이터가 없습니다.

| 데이터    | ID     | 내용                                    |
|-----------|--------|-----------------------------------------|
| 소유 회원 | 미지정 | 샘플을 실제 회원에게 자동 배정하지 않음 |
| 프로젝트  | 1      | LUMEN 남성 향수 SNS 광고                |
| 제작 기준 | 1      | 버전 1, 8개 항목의 전체 기준 텍스트     |
| 요청      | 1~8    | 제공된 Case 1~8 순서                    |

초기 데이터용 ID가 비어 있는 개발 DB에서 사용하세요. 재시작 시 이미 있는 ID는 건너뛰며 기존 데이터와 분석 이력은 변경하지 않습니다.
Case 2와 3은 기획에 적힌 동일한 문구를 각각 별도 요청으로 저장했습니다. 기대 결과와 질문은 SQL 주석에만 기록합니다.
샘플 프로젝트는 `owner_id` 값이 `NULL`이므로 회원의 프로젝트 목록과 상세 조회에서 제외됩니다. API를 직접 확인할 때는 Google 로그인 후 `POST /projects`로 본인 프로젝트를 만들고,
반환된 프로젝트 ID를 사용해 요청 사항을 등록하고 분석을 실행합니다.

분석 호출에는 `OPENAI_API_KEY`가 필요합니다. 당일 검증 기준의 30초 제한은 `AI_ANALYSIS_TIMEOUT=30s`로 설정할 수 있습니다.
Case 8은 접수 후 DB 상태 `COMPLETED`와 빈 `findings`를 기대하며, 안내 문구는 FE에서 표시합니다.
각 결과는 문제 탐지 여부, 불필요한 경고 여부, 근거의 납득 가능성, 질문의 실제 전달 가능성으로 확인합니다.
