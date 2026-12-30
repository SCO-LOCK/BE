# SCO/LOCK -BE

제작 기준과 클라이언트의 새 요청을 비교해, 제작 전에 확인할 사항과 질문 초안을 생성하는 백엔드입니다.

## 🛠️ 개발 환경

| 구분        | 기술 및 버전                                     |
|:------------|:-------------------------------------------------|
| Language    | Java 21                                          |
| Framework   | Spring Boot 4.1.2                                |
| Build Tool  | Gradle 9.8.2 (Wrapper)                           |
| Web         | Spring Web MVC                                   |
| Persistence | Spring Data JPA                                  |
| Database    | MySQL (`local`, `dev`, `halfthon`) · H2 (테스트) |
| Migration   | Flyway (MySQL)                                   |
| AI          | Spring AI 2.0.2 · OpenAI                         |
| API Docs    | springdoc-openapi 3.2.0                          |
| Validation  | Spring Boot Starter Validation                   |
| Library     | Lombok                                           |
| Test        | Spring Boot Test · JUnit Platform                |

## Spring 프로필

| 프로필                 | DB                    | 스키마 관리             | 샘플 데이터       |
|------------------------|-----------------------|-------------------------|-------------------|
| `local` (기본값)       | 로컬 MySQL            | Flyway + Hibernate 검증 | `db/local` 포함   |
| `dev`                  | 개발 서버 MySQL (RDS) | Flyway + Hibernate 검증 | 없음              |
| `test`                 | H2 메모리 DB          | Hibernate `create-drop` | 테스트별 설정     |
| `halfthon` (기존 배포) | 기존 MySQL            | Hibernate `update`      | Spring SQL 초기화 |

### AWS 개발 서버 실행

배포할 때는 `SPRING_PROFILES_ACTIVE=dev`만 지정합니다. [환경 변수 예시](.env.dev.example)를 참고해 실행 환경에 값을 주입하세요. 애플리케이션은 `.env.dev` 파일을
자동으로 읽지 않습니다.

| 환경 변수                                       | 설정 방법                                                                                     |
|-------------------------------------------------|-----------------------------------------------------------------------------------------------|
| `DB_URL`                                        | RDS MySQL JDBC URL. 예시 형식은 `jdbc:mysql://<RDS 엔드포인트>:3306/scolock_db`               |
| `DB_USERNAME`, `DB_PASSWORD`                    | 대상 DB에서 마이그레이션과 데이터 읽기·쓰기가 가능한 계정                                     |
| `OPENAI_API_KEY`                                | 애플리케이션 시작에 필요한 API 키                                                             |
| `GUEST_ALLOWED_ORIGINS`                         | 허용할 프론트엔드 주소. 경로와 끝의 슬래시를 제외하고 여러 주소는 쉼표로 구분                 |
| `GUEST_COOKIE_SECURE`, `GUEST_COOKIE_SAME_SITE` | 기본값은 `true`, `Lax`. 프론트와 API가 서로 다른 사이트라면 HTTPS에서 `true`, `None`으로 설정 |
| `PORT`                                          | 기본값 `8081`                                                                                 |
| `S3_BUCKET`, `AWS_REGION`                       | 파일 업로드를 사용할 때 지정                                                                  |

최초 배포 전 빈 DB를 준비합니다. 앱이 시작되면 `flyway_schema_history`에서 공통 마이그레이션 적용 이력을 확인할 수 있습니다. `dev`에서는 SQL 출력과 Open Session in
View를 끕니다.

## Docker Compose

Docker Compose v2와 BuildKit을 사용합니다. 두 구성 모두 Spring `dev` 프로필을 실행하며 앱 포트는 호스트의 `127.0.0.1`에만 연결합니다.

### 로컬에서 배포 구성 검증

프로젝트 루트에서 실행하면 Java 21 앱 이미지를 빌드하고 MySQL 8.4 컨테이너가 쿼리를 받을 수 있을 때 앱을 시작합니다. 호스트에 설치된 MySQL이나 RDS에 연결하지 않습니다.

```bash
docker compose -f compose.local.yaml up -d --build --wait
curl -fsS http://127.0.0.1:8081/health
docker compose -f compose.local.yaml logs -f app
```

- 포트가 사용 중이라면 첫 명령 앞에 `LOCAL_APP_PORT=18081`을 붙이고 해당 포트로 접속합니다.
- 로컬 HTTP 테스트용으로 Secure 쿠키를 끄고 임시 AI 키를 사용합니다. 실제 AI 호출과 S3 업로드에는 별도 설정이 필요합니다.
- `docker compose -f compose.local.yaml down`으로 종료해도 MySQL 데이터는 전용 볼륨에 남습니다.

### EC2에서 ECR 이미지 실행

EC2에는 [compose.yaml](compose.yaml)과 값을 채운 `.env.dev`를 같은 디렉터리에 둡니다. ECR 로그인 후 `APP_IMAGE`에 커밋 SHA로 태그한 전체 이미지 URI를
지정합니다. 아래 URI는 예시입니다.

```bash
chmod 600 .env.dev
export APP_IMAGE=123456789012.dkr.ecr.ap-northeast-2.amazonaws.com/scolock-be-dev:abc1234
docker compose config -q
docker compose pull
docker compose up -d --wait --wait-timeout 150
curl -fsS http://127.0.0.1:8081/health
```

Compose가 `.env.dev`를 컨테이너에 전달하고 프로필과 포트를 `dev`, `8081`로 고정합니다. DB는 `DB_URL`로 지정한 외부 MySQL을 사용합니다. 호스트에서 실행하는 리버스 프록시는
`http://127.0.0.1:8081`로 연결합니다.
헬스 체크는 HTTP 응답을 확인합니다. 시작에 실패하면 `docker compose logs --tail=100 app`으로 DB 연결과 Flyway 로그를 확인합니다.

## 로컬 실행 및 테스트

- 활성 프로필을 지정하지 않으면 `local` 프로필을 사용합니다.
- Java 21과 MySQL이 필요합니다. 로컬 접속 대상은 `localhost:3306/scolock_db`이며, 실행 전에 데이터베이스를 생성하고 접속 계정을 준비해야 합니다.
- `DB_USERNAME`, `DB_PASSWORD`, `OPENAI_API_KEY`를 실행 환경 변수로 설정합니다. 현재 설정에서는 애플리케이션 시작 시에도 API 키 설정이 필요합니다.
- IntelliJ 실행 구성에서도 환경 변수 이름 앞뒤에 공백이 없어야 합니다. 예를 들어 ` DB_PASSWORD`는 `DB_PASSWORD`와 다른 이름이므로 비밀번호가 전달되지 않습니다.
- `.env`를 자동으로 불러오는 설정은 없습니다. 터미널 환경 변수 또는 IDE 실행 구성에 값을 지정합니다.
- Flyway를 처음 적용할 때는 **빈 데이터베이스**가 필요합니다. 기존 `scolock_db`에 테이블이 있다면 아래 전환 절차를 따르세요.
- 기본 테스트는 `test` 프로필과 H2를 사용하며 실제 OpenAI API 키가 필요하지 않습니다. MySQL 통합 테스트는 별도로 활성화합니다.

macOS / Linux:

```bash
# 애플리케이션 실행에는 DB_USERNAME, DB_PASSWORD, OPENAI_API_KEY가 필요합니다.
./gradlew bootRun
./gradlew test
```

Windows PowerShell:

```powershell
# 애플리케이션 실행에는 DB_USERNAME, DB_PASSWORD, OPENAI_API_KEY가 필요합니다.
.\gradlew.bat bootRun
.\gradlew.bat test
```

`halfthon` 프로필로 실행하려면 `SPRING_PROFILES_ACTIVE=halfthon`과 MySQL JDBC URL인 `DB_URL`을 추가로 설정합니다.
DB 계정과 AI 키는 로컬과 동일한 환경 변수를 사용합니다. 기본 포트는 `8081`이며, `halfthon`에서는 `PORT`로 변경할 수 있습니다.

`Unable to determine Dialect without JDBC metadata`가 발생하면 앞선 로그의 JDBC 연결 오류를 확인하고 MySQL 실행 여부, 데이터베이스 존재 여부, 환경 변수 이름과
인증 정보를 확인합니다. 연결 실패 상태에서 dialect만 지정해도 DB 연결 문제는 해결되지 않습니다.

## Flyway로 스키마 관리

기존 로컬 DB를 보존하려면 MySQL에 새 DB를 만들고 실행 계정에 해당 DB의 테이블 생성·변경 및 데이터 읽기·쓰기 권한을 부여합니다.

```sql
CREATE
DATABASE scolock_local CHARACTER SET utf8mb4;
```

실행 환경에 `LOCAL_DB_NAME=scolock_local`을 추가한 뒤 `./gradlew bootRun`을 실행합니다. 기본 DB인 `scolock_db`가 비어 있으면 이 설정은 생략할 수 있습니다.
이력이 없는 기존 테이블을 자동으로 baseline 처리하지 않습니다.

앱 시작 시 Flyway가 `src/main/resources/db/migration`의 SQL을 순서대로 적용하고 Hibernate가 `ddl-auto=validate`로 매핑을 검증합니다.

- `V1__init_schema.sql`은 게스트 서비스에서 사용하는 테이블 9개와 제약조건, 인덱스를 생성합니다. 일반 회원 `User`는 `GuestPersistenceConfig`에서 제외됩니다.
- `V2__create_spring_session_tables.sql`은 게스트 세션과 속성을 저장할 테이블 2개를 생성합니다.
- 적용 이력은 `flyway_schema_history`에서 확인합니다. 이미 적용한 버전 파일은 수정하지 않고 다음 번호로 `V3__add_project_status.sql`과 같은 파일을 추가합니다.
- `local`에서만 Flyway에 `db/local` 경로를 추가합니다. 기존 `halfthon`과 H2 `test` 프로필은 Flyway를 비활성화합니다.

### MySQL 마이그레이션 통합 테스트

로컬 MySQL에 테스트 전용 DB `scolock_flyway_test`를 만들고 `DB_USERNAME`, `DB_PASSWORD`를 설정합니다.
아래 명령은 `dev` 프로필에서 DB 연결을 로컬 테스트 전용 DB로 지정해 공통 마이그레이션, Hibernate 검증, 로컬 샘플 데이터 제외, 재실행 및 JDBC 세션 저장·조회를 확인합니다.
포트 변수가 없으면 이 테스트는 건너뜁니다.

```bash
FLYWAY_TEST_MYSQL_PORT=3306 ./gradlew test --rerun --tests '*FlywayMigrationTests'
```

## 프로젝트 생성 시 파일 첨부

파일을 업로드하려면 서버 실행 환경에 `S3_BUCKET`(기존 버킷 이름)과 `AWS_REGION`(버킷 리전)을 설정합니다.
AWS SDK는 기본 자격 증명 체인을 사용합니다. 로컬에서는 AWS 프로필을, 배포 환경에서는 IAM 역할을 사용할 수 있습니다.
해당 자격 증명에는 버킷의 `projects/*` 객체에 대한 `s3:PutObject`와 롤백 정리용 `s3:DeleteObject` 권한이 필요합니다.

```bash
curl http://localhost:8081/projects \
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

후보를 모두 저장하면 제작 기준은 검토 가능한 초안 상태가 됩니다. 추출 성공·실패와 관계없이 최초 입력 텍스트, 첨부파일, 문서에서 추출한 텍스트를 보존합니다. 사용자당 동시 AI 작업은 한 건이며, 베타 기간에는
게스트 세션으로 사용자를 구분합니다.

## Swagger API 문서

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
- 결과 전체는 `analysis_runs.result_json`에 저장하고, `findings`의 각 항목은 같은 트랜잭션에서 `analysis_items`에 저장합니다.
  각 항목은 `analysis_run_id`로 분석과 연결되며, `item_order`는 위 우선순위로 정렬한 뒤 1부터 부여합니다. 같은 유형 안에서는 AI의 판단 순서를 유지합니다.
  `title`, `request_excerpt`, `reason`, `suggested_question`은 그대로 저장하고, `type`은 `classification`,
  `existing_baseline`은 `criteria_evidence`에 저장합니다. 빈 `findings`는 항목을 생성하지 않고 분석을 완료합니다.
- UI의 Loading/CTA 비활성화, 질문 복사, 화면 이동은 프런트엔드에서 처리합니다. 파일 첨부는 하프톤 제외 조건에 따라 포함하지 않습니다.
- 분석 요청에는 유효한 게스트 세션이 필요합니다.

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

| 데이터        | ID  | 내용                                |
|---------------|-----|-------------------------------------|
| 게스트 사용자 | 1   | 하프톤 샘플 프로젝트 소유자         |
| 프로젝트      | 1   | LUMEN 남성 향수 SNS 광고            |
| 제작 기준     | 1   | 버전 1, 8개 항목의 전체 기준 텍스트 |
| 요청          | 1~8 | 제공된 Case 1~8 순서                |

초기 데이터용 ID가 비어 있는 개발 DB에서 사용하세요. 재시작 시 이미 있는 ID는 건너뛰며 기존 데이터와 분석 이력은 변경하지 않습니다.
Case 2와 3은 기획에 적힌 동일한 문구를 각각 별도 요청으로 저장했습니다. 기대 결과와 질문은 SQL 주석에만 기록합니다.
샘플 프로젝트는 초기 데이터의 게스트에 속합니다. 브라우저에서 분석 API를 테스트할 때는 `POST /guest`로 세션을 발급받고, 같은 세션에서 프로젝트와 요청을 생성한 뒤 반환된 ID로 분석을 호출합니다.

분석 호출에는 `OPENAI_API_KEY`가 필요합니다. 당일 검증 기준의 30초 제한은 `AI_ANALYSIS_TIMEOUT=30s`로 설정할 수 있습니다.
Case 8은 접수 후 DB 상태 `COMPLETED`와 빈 `findings`를 기대하며, 안내 문구는 FE에서 표시합니다.
각 결과는 문제 탐지 여부, 불필요한 경고 여부, 근거의 납득 가능성, 질문의 실제 전달 가능성으로 확인합니다.
