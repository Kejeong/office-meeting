# 회의실 예약 시스템

사내 구성원이 회의실을 찾아 예약하고, 관리자가 승인하는 예약 시스템입니다. API 서버와 화면이 함께 들어 있습니다.

![예약 화면](docs/images/booking.png)

- **API 서버**: Java 21, Spring Boot 4.2, Spring Security + JWT, JPA, PostgreSQL 17, Flyway, Docker Compose
- **화면**: React 19, TypeScript, Vite
- **문서**: [요구사항](docs/requirements.md), [설계](docs/design.md), [테스트 시나리오](docs/test-scenarios.md), [개발 규칙](CLAUDE.md), API 명세서(앱을 켠 뒤 `/swagger-ui/index.html`)

## 실행 방법

**준비물**: JDK 21, Docker, Node.js 22.12 이상(또는 20.19 이상의 20 버전). 5432번, 8080번, 5173번 포트가 비어 있어야 합니다.

**1. 설정 파일을 만듭니다.**

```bash
cp .env.example .env
```

`.env`를 열어 아래 값을 채웁니다. 나머지는 그대로 둬도 됩니다.

| 이름 | 넣을 값 |
|---|---|
| `DB_PASSWORD` | 원하는 DB 비밀번호. 따옴표, `$`, `#`, `\`, 공백은 쓰지 않습니다 |
| `JWT_SECRET` | 로그인 토큰 서명 키. `openssl rand -hex 32`로 만든 값 |
| `ADMIN_PASSWORD` | 첫 관리자의 비밀번호. 8자 이상이고, 쓸 수 없는 문자는 위와 같습니다 |

**2. 데이터베이스를 켭니다.**

```bash
docker compose up -d --wait
```

**3. API 서버를 켭니다.**

```bash
./gradlew bootRun
```

테이블과 장소 5곳, 첫 관리자 계정은 서버가 켜질 때 자동으로 만들어집니다.

**4. 새 터미널에서 화면을 켭니다.**

```bash
cd frontend
npm ci
npm run dev
```

**5. http://localhost:5173 에 접속합니다.** `admin@officemeeting.example`과 `ADMIN_PASSWORD`에 넣은 값으로 로그인합니다. 구성원 계정은 로그인 화면에서 가입을 신청한 뒤, 관리자가 **구성원 관리**의 **가입 대기** 탭에서 승인하면 쓸 수 있습니다. 가입은 `@officemeeting.example` 이메일로만 할 수 있습니다.

API만 호출해 보려면 http://localhost:8080/swagger-ui/index.html 을 엽니다. 로그인해서 받은 `accessToken`을 오른쪽 위 **Authorize**에 넣으면 됩니다.

> `DB_PASSWORD`는 데이터베이스를 처음 켤 때 정해집니다. 나중에 바꾸려면 `docker compose down -v`로 데이터를 지우고 다시 켜야 합니다. `ADMIN_PASSWORD`도 관리자 계정을 처음 만들 때만 쓰입니다.

## 테스트 방법

데이터베이스를 켠 상태에서 실행합니다. 테스트는 별도의 데이터베이스(`office_meeting_test`)를 쓰므로 실행 중인 앱의 데이터는 바뀌지 않습니다.

```bash
./gradlew check
```

예약 테스트만 실행하려면 이렇게 합니다.

```bash
./gradlew test --tests '*reservation*'
```

결과는 `build/reports/tests/test/index.html`에서 볼 수 있습니다. 테스트 125개가 무엇을 확인하는지는 [테스트 시나리오](docs/test-scenarios.md)에 정리했습니다. 테스트는 대부분 실제로 켜진 서버에 HTTP로 요청하고 진짜 PostgreSQL에 저장해서, 동시 예약과 권한까지 실제와 같은 조건으로 확인합니다.

화면은 자동 테스트 없이 브라우저에서 직접 확인했습니다. 타입 검사와 빌드는 `frontend` 폴더에서 `npm run build`로 합니다.

## 화면

| 화면 | 할 수 있는 일 |
|---|---|
| 로그인, 가입 신청 | 회사 이메일로 가입을 신청하고 로그인합니다 |
| 예약하기 | 하루 시간표에서 빈칸을 눌러 예약합니다. 건물, 인원, 장비, 지금 빈 곳으로 걸러 봅니다. 관리자는 예약을 눌러 승인, 거절, 취소합니다 |
| 내 예약 | 예약 상태와 거절 사유를 보고, 제목과 설명을 고치거나 취소합니다 |
| 비밀번호 변경 | 오른쪽 위의 내 이름을 눌러 비밀번호를 바꿉니다 |
| 예약 승인 (관리자) | 승인 대기 신청을 승인하거나 사유를 적어 거절합니다 |
| 구성원 관리 (관리자) | 가입 승인과 거절, 관리자 지정과 해제, 임시 비밀번호 발급, 계정 비활성화를 합니다 |

| 관리자의 예약 처리 | 구성원 관리 |
|---|---|
| ![관리자의 예약 처리](docs/images/approval.png) | ![구성원 관리](docs/images/members.png) |

## API

| 누가 | 기능 | API |
|---|---|---|
| 누구나 | 가입 신청 | `POST /api/members` |
| 누구나 | 로그인 | `POST /api/auth/login` |
| 구성원 | 내 정보 | `GET /api/members/me` |
| 구성원 | 비밀번호 변경 | `PUT /api/members/me/password` |
| 구성원 | 장소 검색(건물, 인원, 장비) | `GET /api/places` |
| 구성원 | 장소 상세 | `GET /api/places/{id}` |
| 구성원 | 장소 시간표 | `GET /api/places/{placeId}/reservations?date=` |
| 구성원 | 예약 신청 | `POST /api/reservations` |
| 구성원 | 내 예약 | `GET /api/reservations/me` |
| 구성원 | 제목과 설명 수정 | `PUT /api/reservations/{id}` |
| 구성원 | 내 예약 취소 | `POST /api/reservations/{id}/cancel` |
| 관리자 | 상태별 구성원 목록 | `GET /api/admin/members?status=` |
| 관리자 | 가입 승인, 거절 | `POST /api/admin/members/{id}/approve`, `/reject` |
| 관리자 | 관리자 지정, 해제 | `POST /api/admin/members/{id}/grant-admin`, `/revoke-admin` |
| 관리자 | 임시 비밀번호 발급 | `POST /api/admin/members/{id}/temporary-password` |
| 관리자 | 계정 비활성화 | `POST /api/admin/members/{id}/deactivate` |
| 관리자 | 예약 승인 대기 목록 | `GET /api/admin/reservations` |
| 관리자 | 예약 승인, 거절, 취소 | `POST /api/admin/reservations/{id}/approve`, `/reject`, `/cancel` (거절과 취소는 `{"reason": "사유"}` 필수) |

### 예시

로그인합니다. `ADMIN_PASSWORD`에 넣은 값을 씁니다.

```bash
curl -X POST localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email": "admin@officemeeting.example", "password": "관리자 비밀번호"}'
```

받은 `accessToken`을 넣고 예약을 신청합니다. 날짜는 내일 이후로 바꿉니다.

```bash
TOKEN=받은_accessToken
curl -X POST localhost:8080/api/reservations \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"placeId": "RM-101", "date": "2027-02-01", "startTime": "10:00", "endTime": "11:00", "title": "주간 회의"}'
```

```json
{
  "id": 1,
  "placeId": "RM-101",
  "placeName": "아폴로",
  "date": "2027-02-01",
  "startTime": "10:00",
  "endTime": "11:00",
  "title": "주간 회의",
  "description": null,
  "status": "CONFIRMED",
  "reason": null
}
```

같은 요청을 한 번 더 보내면 겹치는 예약이라 409로 거절됩니다. 오류는 이 형식으로 응답하고, 화면은 `code`로 업무 오류를 구분합니다.

```json
{
  "status": 409,
  "title": "Conflict",
  "detail": "이미 예약된 시간입니다.",
  "code": "TIME_ALREADY_BOOKED"
}
```

## 예약 규칙

- 승인이 필요한지는 장소마다 다릅니다. 제우스(RM-102)만 관리자가 승인해야 확정되고, 나머지는 신청하면 바로 확정됩니다.
- 점검 중인 아테나(RM-202)는 예약할 수 없습니다.
- 처리되지 않은 신청은 시작 시각이 되면 자동으로 취소됩니다.
- 거절되거나 취소되면 그 시간을 바로 다시 예약할 수 있습니다.

전체 규칙은 [요구사항](docs/requirements.md)에, 상태가 바뀌는 흐름은 [설계 문서](docs/design.md#4-예약-상태)에 있습니다.

## 설계

- **겹치는 예약**은 PostgreSQL 배타 제약으로 막아, 동시에 신청해도 하나만 저장됩니다.
- **승인, 거절, 취소**가 동시에 들어오면 비관적 락으로 하나씩 처리합니다.
- **권한**은 요청마다 DB에서 확인해, 관리자 해제나 계정 비활성화가 바로 반영됩니다.
- **구조**는 `member`, `place`, `reservation` 도메인으로 나눈 모놀리스입니다.

그렇게 정한 이유와 ERD, 오류 처리는 [설계 문서](docs/design.md)에 있습니다.

## 알아둘 점

- 관리자는 두 명 이상 두는 것이 좋습니다. 마지막 관리자는 해제하거나 비활성화할 수 없고, 관리자가 한 명뿐일 때 비밀번호를 잊으면 임시 비밀번호를 발급할 사람이 없습니다.
- 비밀번호를 바꿔도 이미 발급된 로그인 토큰은 만료될 때까지(최대 8시간) 쓸 수 있습니다.
- 주말과 공휴일에도 예약할 수 있고, 화면에는 색과 공휴일 이름으로 표시만 합니다. 공휴일은 2027년만 들어 있어서 해마다 `frontend/src/holidays.ts`에 추가해야 합니다.
- 화면과 API 서버는 지금 로컬 실행만 지원합니다.

## AI 활용

Claude Code를 사용했습니다. **요구사항과 설계 결정, 코드 확인, 커밋, 병합은 직접 진행하고**, AI는 질문, 테스트와 코드 작성, 리뷰를 맡았습니다.

1. **요구사항과 설계**: AI가 선택지와 장단점을 하나씩 질문하고, 결정은 직접 내렸습니다. 결정한 내용은 이슈에 남겼습니다.
2. **테스트와 구현**: 실패하는 테스트를 먼저 쓰고, 통과하는 코드를 작성했습니다.
3. **자동 검사**: [hook](.claude/hooks)이 `src/main`을 바꾼 작업을 마칠 때 전체 테스트를 돌리고, AI의 커밋과 푸시를 막습니다.
4. **리뷰**: 읽기만 할 수 있는 [리뷰 에이전트](.claude/agents/code-reviewer.md)가 검토한 결과를 PR 코멘트 하나로 남깁니다.

AI가 지켜야 할 규칙은 [CLAUDE.md](CLAUDE.md)에 있습니다.
