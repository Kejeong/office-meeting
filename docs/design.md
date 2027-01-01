# 회의실 예약 시스템 설계

무엇을 만드는지는 [요구사항](requirements.md)에, 어떻게 확인했는지는 [테스트 시나리오](test-scenarios.md)에 있다. API 목록은 [README](../README.md#api)에 있다. 이 문서는 어떻게 만들었고 왜 그렇게 정했는지를 적는다.

## 1. 전체 구조

```mermaid
flowchart LR
    B[브라우저<br/>React 화면] -->|/api 요청| V[Vite 개발 서버<br/>5173]
    V -->|그대로 전달| S[Spring Boot API<br/>8080]
    S -->|JPA| D[(PostgreSQL 17<br/>Docker Compose)]
```

- 외부 서비스 없이 로컬에서 모두 실행된다.
- 화면은 같은 주소의 `/api`로 요청하고 Vite가 API 서버로 넘긴다. 그래서 API 서버에 CORS 설정이 필요 없다.
- 테이블과 장소 데이터는 Flyway SQL(`src/main/resources/db/migration`)로 관리한다. 무엇이 언제 바뀌었는지 저장소에 남고, 데이터를 지키면서 테이블을 바꿀 수 있다.

## 2. 패키지와 계층

도메인별 패키지로 나눈 모놀리스다.

| 패키지 | 맡은 일 |
|---|---|
| `member` | 가입, 로그인, 관리자 지정, 계정 관리 |
| `place` | 장소 목록, 검색, 상세 |
| `reservation` | 예약 신청, 조회, 승인, 거절, 취소 |
| `global` | 공통 설정, 오류 처리, 시각 변환. 도메인 패키지를 참조하지 않는다 |

```mermaid
flowchart LR
    R[reservation] --> M[member]
    R --> P[place]
    M -. 비활성화 이벤트 .-> R
```

- 도메인 안에서는 controller → service → repository 방향으로만 호출하고, 트랜잭션은 service에서 시작한다.
- 다른 도메인의 repository를 직접 쓰지 않고 그 도메인의 service를 거친다.
- service는 컨트롤러에 DTO를 반환한다. 엔티티는 트랜잭션 밖으로 나가지 않는다.
- 시간, 상태, 권한에 대한 예약 규칙은 `ReservationRules`에 모았다. 30분 단위는 요청 DTO에서, 시간 겹침은 DB 제약으로 확인한다. 여러 예약을 한꺼번에 취소하는 쿼리의 시작 조건은 `ReservationRules`와 같게 맞춘다.

## 3. 데이터 모델

```mermaid
erDiagram
    member ||--o{ reservation : "신청한다"
    place ||--o{ reservation : "예약된다"
    place ||--o{ place_amenity : "갖춘다"
    member {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar name
        varchar role
        varchar status
        timestamptz created_at
    }
    place {
        varchar id PK
        varchar name
        varchar building
        int floor
        int capacity
        int open_minute
        int close_minute
        int max_booking_minutes "비어 있으면 제한 없음"
        boolean requires_approval
        varchar status
        varchar note
    }
    place_amenity {
        varchar place_id PK, FK
        varchar amenity PK
    }
    reservation {
        bigint id PK
        varchar place_id FK
        bigint member_id FK
        date reservation_date
        int start_minute
        int end_minute
        varchar title
        varchar description
        varchar status
        varchar reason "거절이나 관리자 취소 사유"
        timestamptz created_at
    }
```

- **시각은 자정부터 지난 분으로 저장한다.** 하루가 끝나는 24:00을 Java의 `LocalTime`으로 표현할 수 없기 때문이다. 09:00은 540, 24:00은 1440이다. API에서는 `"09:00"`, `"24:00"` 형식으로 주고받는다.
- **지난 시간은 한국 시간으로 판단한다.** 서버의 시간대를 `main`에서 `Asia/Seoul`로 정하고, 테스트도 같게 맞췄다.

## 4. 예약 상태

```mermaid
flowchart LR
    S([예약 신청]) -->|승인 필요| P[승인 대기<br/>PENDING]
    S -->|바로 확정| C[확정<br/>CONFIRMED]
    P -->|관리자 승인| C
    P -->|거절, 취소| E([거절 또는 취소됨<br/>])
    C -->|취소| E

    classDef wait fill:#FFF3D1,stroke:#D9A400,color:#3D2E00
    classDef ok fill:#D6ECFA,stroke:#0B6FB8,color:#06304F
    classDef done fill:#EEEEEE,stroke:#888888,color:#333333
    class P wait
    class C ok
    class E done
```

승인이 필요한지는 장소마다 다르다. 승인 대기와 확정만 시간을 차지한다. 거절되거나 취소된 예약은 누가 왜 끝냈는지에 따라 아래 네 가지 상태 중 하나로 저장되고, 다시 바뀌지 않는다. 이용 시간이 끝난 예약은 상태를 바꾸지 않아 확정으로 남는다. 요구사항은 [2.7](requirements.md#27-예약-상태)에 있다.

| 저장되는 상태 | 이전 상태 | 언제 바뀌나 |
|---|---|---|
| 거절 `REJECTED` | 승인 대기 | 관리자가 시작 전에 사유를 적고 거절 |
| 취소 `CANCELLED` | 승인 대기, 확정 | 본인이 시작 전에 취소 |
| 관리자 취소 `CANCELLED_BY_ADMIN` | 확정 | 관리자가 끝나기 전에 사유를 적고 취소 |
| 자동 취소 `AUTO_CANCELLED` | 승인 대기 | 처리되지 않은 채 시작 시각이 됨 |
| 자동 취소 `AUTO_CANCELLED` | 승인 대기, 확정 | 시작 전에 신청한 사람의 계정이 비활성화됨 |

## 5. 동시에 들어오는 요청

### 겹치는 예약 신청

같은 장소와 날짜에서 시간이 겹치는 승인 대기나 확정 예약은 PostgreSQL 배타 제약(`ex_reservation_time`)이 막는다.

| 방법 | 판단 |
|---|---|
| 조회해서 비어 있으면 저장 | 두 요청이 동시에 조회하면 둘 다 저장될 수 있어 쓰지 않음 |
| **DB 배타 제약** | 확인과 저장 사이에 틈이 없어 선택 |

저장은 JPA의 `save()` 대신 `INSERT ... ON CONFLICT DO NOTHING`을 쓴다. `save()`로 부하를 주었을 때 동시 신청끼리 교착 상태가 생겼기 때문이다. 바꾼 뒤에는 동시 신청 2,400건에서 교착 상태가 없었고, 가장 느린 응답이 0.16초였다. 저장되지 않으면 "이미 예약된 시간"으로 응답한다.

### 예약 상태 변경

- 승인, 거절, 취소, 제목 수정은 예약 행을 비관적 락으로 잠그고 하나씩 처리한다. 늦은 요청은 앞 요청이 바꾼 상태를 보고 판단하므로, 승인된 뒤에 온 거절은 "이미 처리한 신청"으로 응답한다. 낙관적 락은 제목만 바뀌어도 승인이 실패해서 쓰지 않았다.

- 현재 시각은 락을 얻은 뒤에 구한다. 기다리는 사이 시작된 예약이 승인되거나 본인 취소되지 않게 하기 위해서다.

### 관리자와 계정

- 관리자를 해제하거나 계정을 비활성화할 때는 관리자 전체를 id 순서로 잠그고 다른 관리자가 있는지 확인한다. 두 관리자가 서로를 동시에 해제해도 한 명은 남는다.
- 예약을 신청할 때 신청한 사람의 행을 공유 잠금으로 읽는다. 계정이 비활성화되는 순간 들어온 신청이 남지 않는다.
- 같은 이메일의 가입이 동시에 들어오면 유니크 제약(`uk_member_email`)이 하나만 저장하고, 나머지는 중복 이메일 오류로 응답한다.

## 6. 자동 취소

- **처리되지 않은 신청**: 1분마다 도는 스케줄러가 시작 시각이 지난 승인 대기 신청을 쿼리 하나로 바꾼다. 조회할 때마다 계산하는 방식과 달리 DB에도 실제 상태가 남는다. 바뀌기 전 1분 사이의 승인은 예약 규칙이 막는다.
- **비활성화된 계정의 예약**: `reservation`이 `member`를 참조하므로 `member`가 예약을 직접 취소하면 순환 참조가 된다. 그래서 `member`는 스프링 이벤트로 알리고 `reservation`이 받아 아직 시작하지 않은 승인 대기와 확정 예약을 취소한다. 같은 트랜잭션이라 예약 취소가 실패하면 비활성화도 되돌려진다.

## 7. 인증과 권한

- 로그인하면 8시간짜리 JWT 하나를 발급한다.
- 권한은 토큰에 넣지 않는다. 요청마다 DB에서 계정 상태와 권한을 확인해서, 비활성화나 관리자 해제가 바로 반영된다. 대신 요청마다 조회가 한 번 늘어난다.
- 비밀번호를 바꿔도 이미 발급된 토큰은 만료될 때까지(최대 8시간) 쓸 수 있다.
- `/api/admin/` 아래는 관리자만 쓸 수 있고, 가입, 로그인, API 명세서를 뺀 나머지는 로그인이 필요하다.
- 비밀번호와 임시 비밀번호는 BCrypt로 저장한다. 임시 비밀번호의 원문은 저장하지 않고 발급한 응답에서 한 번만 보여준다.
- 로그인에 실패하면 이메일과 비밀번호 중 무엇이 틀렸는지 알려주지 않는다.
- 다른 구성원의 예약은 예약자 이름, 시간, 상태만 보인다. 예약 번호와 제목은 서버가 본인과 관리자에게만 내려준다.
- DB 비밀번호, JWT 키, 첫 관리자 비밀번호는 `.env`에 두고 저장소에는 `.env.example`만 올린다.

## 8. 오류 처리

service는 `BusinessException(ErrorCode)`를 던지고, `GlobalExceptionHandler`가 모든 오류를 같은 형식(`ProblemDetail`)으로 응답한다. 화면은 응답의 `code`로 오류를 구분한다.

```json
{
  "status": 409,
  "detail": "이미 예약된 시간입니다.",
  "code": "TIME_ALREADY_BOOKED"
}
```

주요 필드만 적었다. 입력값 오류(`INVALID_INPUT`)에는 필드별 문구가 `errors`로 함께 나간다.

## 9. 화면

- React, TypeScript, Vite로 만들고 상태 관리나 UI 라이브러리는 쓰지 않았다.
- 로그인 토큰은 `sessionStorage`에 둔다. 새로고침해도 유지되고 탭을 닫으면 지워진다.
- 화면에서 관리자 기능을 숨기더라도 권한은 API가 다시 확인한다.
- 주말과 공휴일은 색과 공휴일 이름으로 표시만 하고 예약은 받는다. 공휴일은 `frontend/src/holidays.ts`에 직접 추가한다.

## 10. 테스트

- 대부분 실제로 켜진 서버에 HTTP로 요청해서 확인한다. 동시 요청은 여러 요청을 함께 보내고, 자동 취소는 1분을 기다리지 않고 작업을 직접 실행한다.
- 배타 제약처럼 PostgreSQL에만 있는 기능을 쓰므로, 테스트도 Docker Compose의 PostgreSQL을 쓴다. 데이터베이스는 개발용과 나눴다.
- 화면은 자동 테스트 없이 브라우저로 확인했다.
