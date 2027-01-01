# 테스트 시나리오

회의실 예약 시스템 백엔드의 자동 테스트가 무엇을 확인하는지, 코드를 보지 않고도 읽을 수 있게 정리한 문서다.

- **기준**: `main`의 커밋 `2b75e6b`(PR 16 병합)에 있는 `src/test`와, 그 뒤 `feat/frontend` 브랜치에서 추가한 `MyInfoApiTest`
- **규모**: 시나리오 105개. 여러 값을 바꿔 가며 확인하는 시나리오가 있어서 실제로 실행되는 테스트는 125개다.
- **결과**: 2026년 12월 31일 21:36(한국 시간) 실행에서 125개 모두 통과했다. 저장소의 `build/test-results`에 남은 결과 파일을 기준으로 적었다.
- **범위**: 서버 API까지다. 화면(React)은 포함하지 않는다.

## 요약

| 기능 | 시나리오 | 실행되는 테스트 | 확인하는 내용 |
|---|---:|---:|---|
| 1. 회원가입 | 8 | 11 | 회사 이메일 확인, 비밀번호 규칙, 중복 가입 |
| 2. 로그인 | 7 | 7 | 로그인 조건, 토큰 만료와 위조 |
| 3. 가입 승인과 거절 | 8 | 8 | 관리자의 가입 처리, 거절 후 재가입 |
| 4. 장소 탐색 | 6 | 12 | 목록, 조건 검색, 상세 정보 |
| 5. 예약 신청 | 14 | 25 | 겹침, 운영 시간, 최대 시간, 동시 신청 |
| 6. 예약 조회와 수정 | 8 | 8 | 시간표 공개 범위, 내 예약, 제목과 설명 수정 |
| 7. 예약 승인과 거절 | 10 | 10 | 승인, 거절 사유, 대기 목록 |
| 8. 처리되지 않은 신청의 자동 취소 | 3 | 3 | 시작 시각까지 처리되지 않은 신청 |
| 9. 예약 취소 | 10 | 10 | 본인 취소, 관리자 취소 |
| 10. 관리자 지정과 해제 | 8 | 8 | 권한 변경, 마지막 관리자 보호 |
| 11. 계정 비활성화 | 7 | 7 | 계정 차단, 남은 예약 자동 취소 |
| 12. 임시 비밀번호와 비밀번호 변경 | 8 | 8 | 임시 비밀번호 발급, 비밀번호 변경 |
| 13. 내 정보 조회 | 3 | 3 | 로그인한 사람의 이름과 권한 |
| 14. 서버 실행과 API 문서 | 5 | 5 | 서버 실행, API 명세 |
| **합계** | **105** | **125** | |

## 읽는 방법

- **상황**은 시작할 때의 조건, **행동**은 사용자가 하는 일, **기대 결과**는 그때 나와야 하는 결과다.
- 괄호 안의 `409 TIME_ALREADY_BOOKED` 같은 표시는 서버가 돌려주는 상태 번호와 오류 종류다. 화면은 이 값으로 오류를 구분한다.
- 서버 실행과 자동 취소를 빼면, 테스트용 서버를 실제로 켜고 HTTP로 요청해서 확인한다. 데이터는 테스트용 PostgreSQL에 저장한다.
- "시작 시각이 지난 예약"처럼 API로 만들 수 없는 상황은 테스트가 데이터베이스의 예약 날짜와 시각을 직접 바꿔서 만든다.

시나리오에 나오는 장소는 다음과 같다.

| 번호 | 이름 | 건물 | 인원 | 운영 시간 | 최대 시간 | 승인 | 상태 |
|---|---|---|---:|---|---|---|---|
| RM-101 | 아폴로 | 본관 | 6 | 08:00~20:00 | 120분 | 필요 없음 | 사용 가능 |
| RM-102 | 제우스 (대회의실) | 본관 | 20 | 09:00~18:00 | 240분 | 필요 | 사용 가능 |
| RM-201 | 포커스 부스 A | 본관 | 2 | 00:00~24:00 | 60분 | 필요 없음 | 사용 가능 |
| RM-202 | 아테나 | 본관 | 8 | 09:00~19:00 | 제한 없음 | 필요 없음 | 점검 중 |
| RM-301 | 오리온 | 별관 | 10 | 00:00~24:00 | 180분 | 필요 없음 | 사용 가능 |

## 1. 회원가입

테스트 코드: `SignUpApiTest`

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 가입-1 | 아직 가입하지 않은 회사 이메일이 있다 | 이메일, 비밀번호, 이름을 넣고 가입한다 | 승인 대기 상태의 구성원으로 접수된다. 응답에 비밀번호가 들어 있지 않다 |
| 가입-2 | 회사 이메일이 아니다. 개인 메일, 회사 주소 뒤에 글자가 더 붙은 주소, 하위 도메인, 비슷한 가짜 도메인의 4가지 | 각각 가입한다 | 모두 거절된다 (400 `NOT_COMPANY_EMAIL`) |
| 가입-3 | 7자 비밀번호와 8자 비밀번호가 있다 | 각각 가입한다 | 7자는 거절되고 (400 `INVALID_INPUT`), 8자는 접수된다 |
| 가입-4 | 한글 24자(72바이트) 비밀번호와 한글 25자(75바이트) 비밀번호가 있다 | 각각 가입한다 | 24자는 접수되고, 25자는 뒷부분을 잘라 저장하지 않고 거절된다 (400 `PASSWORD_TOO_LONG`) |
| 가입-5 | @가 없는 이메일이 있다 | 가입한다 | 거절된다 (400 `INVALID_INPUT`) |
| 가입-6 | 이름이 공백이거나, 비밀번호와 이름이 아예 없다 | 각각 가입한다 | 거절되고 (400 `INVALID_INPUT`), 어느 항목이 문제인지 알려 준다 |
| 가입-7 | 아직 가입하지 않은 이메일이 있다 | 같은 이메일로 5건을 동시에 가입한다 | 1건만 접수되고, 4건은 중복으로 거절된다 (409 `DUPLICATE_EMAIL`) |
| 가입-8 | 이미 가입한 이메일이 있다 | 같은 이메일을 대문자로 써서 다시 가입한다 | 거절된다 (409 `DUPLICATE_EMAIL`) |

## 2. 로그인

테스트 코드: `LoginApiTest`

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 로그인-1 | 서버 설정으로 첫 관리자가 만들어져 있다 | 첫 관리자가 로그인한다 | 8시간 동안 쓸 수 있는 토큰을 받고, 그 토큰으로 관리자 기능을 쓸 수 있다 |
| 로그인-2 | 첫 관리자 계정이 있다 | 이메일을 대문자로 써서 로그인한다 | 로그인된다 |
| 로그인-3 | 없는 이메일, 그리고 있는 이메일과 틀린 비밀번호가 있다 | 각각 로그인한다 | 두 응답이 완전히 같아서 가입된 이메일인지 알아낼 수 없다 (401 `LOGIN_FAILED`) |
| 로그인-4 | 가입했지만 아직 승인받지 않았다 | 맞는 비밀번호와 틀린 비밀번호로 각각 로그인한다 | 둘 다 로그인되지 않는다. 비밀번호가 맞을 때만 승인 대기 중이라고 알려 주고 (403 `MEMBER_PENDING`), 틀리면 일반 로그인 실패다 (401 `LOGIN_FAILED`) |
| 로그인-5 | 토큰이 없거나, 서명을 위조한 토큰이 있다 | 토큰 없이, 그리고 위조한 토큰으로 관리자 기능을 요청한다. 위조한 토큰은 로그인 요청에도 붙여 본다 | 모두 로그인이 필요하다고 응답한다 (401 `LOGIN_REQUIRED`) |
| 로그인-6 | 깨진 형식의 요청, 그리고 지원하지 않는 방식(GET)의 로그인 요청이 있다 | 각각 보낸다 | 400과 405로 거절되고, 두 응답 모두 오류 종류가 들어 있다 (`INVALID_REQUEST`) |
| 로그인-7 | 9시간 전에 발급되어 1시간 전에 만료된 토큰이 있다 | 관리자 기능을 요청한다 | 로그인이 필요하다고 응답한다 (401 `LOGIN_REQUIRED`) |

## 3. 가입 승인과 거절

테스트 코드: `MemberApprovalApiTest`

모든 시나리오는 구성원 한 명이 가입하고 승인을 기다리는 상태에서 시작한다.

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 가입승인-1 | 승인 대기 중인 구성원이 있다 | 관리자가 승인한다 | 승인 상태가 되고, 대기 목록에서 빠지고, 그 구성원이 로그인할 수 있다 |
| 가입승인-2 | 승인 대기 중인 구성원이 있다 | 관리자가 거절한다. 그 사람이 같은 이메일, 새 비밀번호, 새 이름으로 다시 가입하고 관리자가 승인한다 | 거절된 동안에는 로그인할 수 없다 (403 `MEMBER_REJECTED`). 다시 가입하면 승인 대기가 되고, 승인 후 새 비밀번호로만 로그인된다 |
| 가입승인-3 | 관리자가 이미 승인했다 | 다시 승인하거나 거절한다 | 둘 다 거절된다 (409 `ALREADY_PROCESSED`) |
| 가입승인-4 | 승인 대기 중인 구성원이 있다 | 승인과 거절을 동시에 요청한다 | 하나만 처리되고, 다른 하나는 거절된다 (409) |
| 가입승인-5 | 이미 승인된 이메일이 있다 | 다른 사람이 그 이메일과 다른 비밀번호로 가입한다 | 거절된다 (409 `DUPLICATE_EMAIL`). 원래 비밀번호로 로그인되고, 다른 사람이 넣은 비밀번호로는 로그인되지 않는다 |
| 가입승인-6 | 없는 가입 번호가 있다 | 관리자가 승인한다 | 찾을 수 없다고 응답한다 (404 `MEMBER_NOT_FOUND`) |
| 가입승인-7 | 관리자로 로그인했다 | 상태를 빼거나 없는 상태를 넣고 구성원 목록을 조회한다 | 거절된다 (400 `INVALID_REQUEST`) |
| 가입승인-8 | 관리자가 아닌 구성원으로 로그인했다 | 대기 목록 조회, 승인, 거절을 요청한다 | 모두 권한이 없다고 응답한다 (403 `ACCESS_DENIED`) |

## 4. 장소 탐색

테스트 코드: `PlaceApiTest`

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 장소-1 | 구성원으로 로그인했다 | 장소 목록을 조회한다 | 장소 5곳의 정보가 제공받은 JSON과 같다. 원본에서 비어 있던 오리온의 운영 시간은 00:00~24:00으로 나온다 |
| 장소-2 | 구성원으로 로그인했다 | 건물, 최소 인원, 장비 조건을 바꿔 가며 찾는다. 조건 하나, 여러 조건, 맞는 곳이 없는 조건, 비워 둔 조건을 포함한 7가지 | 넣은 조건에 모두 맞는 장소만 나온다. 맞는 곳이 없으면 빈 목록이고, 비워 둔 조건은 쓰지 않는다. 예: 본관, 8명 이상, 모니터로 찾으면 아테나만 나온다 |
| 장소-3 | 구성원으로 로그인했다 | 없는 장비(SOFA)나 숫자가 아닌 인원(many)으로 찾는다 | 둘 다 거절된다 (400 `INVALID_REQUEST`) |
| 장소-4 | 점검 중인 장소 아테나가 있다 | 상세 정보를 조회한다 | 이름과 운영 시간, 점검 중이라는 상태, 점검 이유가 보인다 |
| 장소-5 | 없는 장소 번호가 있다 | 상세 정보를 조회한다 | 찾을 수 없다고 응답한다 (404 `PLACE_NOT_FOUND`) |
| 장소-6 | 로그인하지 않았다 | 장소 목록과 상세 정보를 조회한다 | 둘 다 로그인이 필요하다고 응답한다 (401 `LOGIN_REQUIRED`) |

## 5. 예약 신청

테스트 코드: `ReservationRequestApiTest`

모든 시나리오는 승인된 구성원으로 로그인한 상태에서 시작한다. 날짜를 따로 적지 않으면 아직 예약이 없는 미래 날짜다.

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 신청-1 | 승인이 필요 없는 장소(아폴로)가 있다 | 10:00~11:00을 신청한다 | 바로 확정되고, 응답에 장소, 날짜, 시간, 제목이 신청한 대로 나온다 |
| 신청-2 | 승인이 필요한 장소(제우스)가 있다 | 10:00~11:00을 신청한다. 이어서 다른 사람이 10:30~11:30을 신청한다 | 첫 신청은 승인 대기가 된다. 대기 중에도 시간을 차지하므로 다른 사람의 신청은 거절된다 (409 `TIME_ALREADY_BOOKED`) |
| 신청-3 | 같은 장소에 10:00~12:00 신청이 있다 | 겹치는 시간을 신청한다. 똑같은 시간, 앞부분, 뒷부분, 안쪽, 전체를 감싸는 시간의 5가지 | 모두 거절된다 (409 `TIME_ALREADY_BOOKED`) |
| 신청-4 | 아폴로에 10:00~11:00 예약이 있다 | 바로 앞(09:00~10:00), 바로 뒤(11:00~12:00), 다른 장소의 같은 시간, 다른 날짜의 같은 시간을 신청한다 | 모두 접수된다 |
| 신청-5 | 아폴로의 그 날짜가 비어 있다 | 두 사람이 10:00~11:00과 10:30~11:30을 4건씩, 모두 8건을 동시에 신청한다 | 1건만 접수되고, 7건은 거절된다 (409 `TIME_ALREADY_BOOKED`) |
| 신청-6 | 24시간 여는 장소(포커스 부스 A, 오리온)가 있다 | 23:00~24:00과 23:30~24:00을 각각 신청한다 | 둘 다 접수되고, 종료 시각이 24:00으로 나온다 |
| 신청-7 | 한 번에 120분까지 쓸 수 있는 아폴로가 있다 | 150분과 120분을 각각 신청한다 | 150분은 거절되고 (400 `BOOKING_TOO_LONG`), 120분은 접수된다 |
| 신청-8 | 08:00~20:00에 여는 아폴로가 있다 | 07:30~08:30, 19:30~20:30, 08:00~09:00, 19:00~20:00을 신청한다 | 운영 시간을 벗어난 앞의 두 건은 거절되고 (400 `OUTSIDE_OPERATING_HOURS`), 뒤의 두 건은 접수된다 |
| 신청-9 | 점검 중인 장소(아테나)와 없는 장소 번호가 있다 | 각각 신청한다 | 점검 중인 장소는 409 `PLACE_UNDER_MAINTENANCE`, 없는 장소는 404 `PLACE_NOT_FOUND`로 거절된다 |
| 신청-10 | 한국 시간으로 어제인 날짜, 그리고 지금이 속한 30분이 있다 | 각각 신청한다 | 둘 다 거절된다 (400 `PAST_TIME`). 이미 시작한 30분도 지난 시간으로 본다 |
| 신청-11 | 종료가 시작보다 이르거나 같은 시간 3가지가 있다 (11:00~10:00, 10:00~10:00, 24:00~24:00) | 각각 신청한다 | 모두 거절된다 (400 `INVALID_TIME_RANGE`) |
| 신청-12 | 30분 단위가 아니거나 시각으로 볼 수 없는 값 6가지가 있다 (10:15, 10:45, 9:00, 24:30, 25:00, 오전과 오후) | 각각 신청한다 | 모두 거절된다 (400 `INVALID_INPUT`). 한 자리 시각은 09:00처럼 써야 한다 |
| 신청-13 | 제목을 뺀 신청과, 제목은 있고 설명은 없는 신청이 있다 | 각각 신청한다 | 제목이 없으면 거절되고 (400 `INVALID_INPUT`), 설명은 없어도 접수된다 |
| 신청-14 | 설명을 적은 신청이 있다 | 신청한 뒤 내 예약을 조회한다 | 적은 설명이 그대로 보인다 |

## 6. 예약 조회와 수정

테스트 코드: `ReservationViewApiTest`

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 조회-1 | 제우스에 같은 날 예약 2건이 있고, 다른 장소와 다른 날짜에도 예약이 있다 | 제우스의 그 날짜 시간표를 조회한다 | 그 장소와 날짜의 2건만 시간 순서로 보인다 |
| 조회-2 | 확정된 예약이 있다 | 다른 구성원, 예약한 본인, 관리자가 각각 시간표를 조회한다 | 다른 구성원에게는 예약자 이름, 시간, 상태만 보인다. 본인과 관리자에게는 예약 번호와 제목도 보인다 |
| 조회-3 | 관리자가 거절한 신청이 있다 | 시간표를 조회한다 | 거절된 신청은 보이지 않는다 |
| 조회-4 | 없는 장소, 빠진 날짜, 없는 날짜(2027-02-30)가 있다 | 각각 시간표를 조회한다 | 없는 장소는 404 `PLACE_NOT_FOUND`, 날짜가 없거나 잘못되면 400 `INVALID_REQUEST`로 응답한다 |
| 조회-5 | 내 예약 2건과 다른 사람의 예약 1건이 있다 | 내 예약을 조회한다 | 내 예약 2건만 늦은 날짜부터 보이고, 장소 이름과 제목이 나온다 |
| 조회-6 | 아직 시작하지 않은 내 예약이 있다 | 제목과 설명을 바꾼 뒤, 설명을 비워서 다시 수정한다 | 바꾼 제목과 설명이 반영되고, 비운 설명은 지워진다 |
| 조회-7 | 내 예약이 있다 | 다른 구성원과 관리자가 수정한다. 본인은 없는 예약을 수정하고, 제목을 공백으로 바꾼다 | 관리자를 포함해 본인이 아니거나 없는 예약이면 404 `RESERVATION_NOT_FOUND`, 제목이 공백이면 400 `INVALID_INPUT`으로 거절된다 |
| 조회-8 | 시작 시각이 지난 내 예약이 있다 | 제목을 수정한다 | 거절된다 (409 `RESERVATION_ALREADY_STARTED`) |

## 7. 예약 승인과 거절

테스트 코드: `ReservationApprovalApiTest`

모든 시나리오는 구성원 한 명이 승인이 필요한 장소(제우스)를 신청해 승인을 기다리는 상태에서 시작한다.

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 승인-1 | 승인 대기 중인 신청이 있다 | 관리자가 승인한다 | 확정된다. 신청한 사람의 내 예약에도 확정으로 보인다 |
| 승인-2 | 관리자가 직접 신청한 승인 대기 신청이 있다 | 그 관리자가 승인한다 | 확정된다 |
| 승인-3 | 승인 대기 중인 신청이 있다 | 관리자가 사유를 적고 거절한다. 이어서 다른 사람이 같은 시간을 신청한다 | 거절 상태가 되고, 신청한 사람이 내 예약에서 사유를 본다. 다른 사람의 신청은 접수된다 |
| 승인-4 | 승인 대기 중인 신청이 있다 | 사유 없이, 공백으로, 501자 사유로 각각 거절한다 | 모두 받아들여지지 않는다 (400 `INVALID_INPUT`) |
| 승인-5 | 이미 승인한 신청과, 승인 없이 바로 확정된 예약이 있다 | 승인한 신청을 다시 승인하거나 거절하고, 바로 확정된 예약을 승인한다 | 모두 거절된다 (409 `ALREADY_PROCESSED`) |
| 승인-6 | 승인 대기 중인 신청이 있다 | 승인과 거절을 동시에 요청한다 | 하나만 처리되고 다른 하나는 거절된다 (409 `ALREADY_PROCESSED`). 최종 상태는 처리된 쪽과 같다 |
| 승인-7 | 승인 대기 중인 신청이 있다 | 관리자의 승인과 신청한 사람의 제목 수정을 동시에 요청한다 | 둘 다 성공하고, 확정 상태와 바뀐 제목이 모두 남는다 |
| 승인-8 | 시작 시각이 지난 승인 대기 신청이 있다 | 관리자가 승인하거나 거절한다 | 둘 다 거절된다 (409 `RESERVATION_ALREADY_STARTED`) |
| 승인-9 | 날짜와 시간이 다른 승인 대기 신청 여러 건과 이미 승인한 신청이 있다 | 관리자가 대기 목록을 조회한다 | 승인 대기인 신청만 시작이 가까운 순서로 보이고, 신청한 사람, 장소 이름, 제목이 나온다 |
| 승인-10 | 관리자가 아닌 구성원, 그리고 없는 예약 번호가 있다 | 구성원이 대기 목록 조회, 승인, 거절을 요청하고, 관리자가 없는 예약을 승인한다 | 구성원의 요청은 모두 403 `ACCESS_DENIED`, 없는 예약은 404 `RESERVATION_NOT_FOUND`로 응답한다 |

## 8. 처리되지 않은 신청의 자동 취소

테스트 코드: `ReservationAutoCancelTest`

자동 취소는 실제로는 1분마다 실행된다. 테스트는 1분을 기다리지 않고 자동 취소 작업을 직접 실행한다.

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 자동취소-1 | 시작 시각이 지난 승인 대기 신청이 있다 | 자동 취소 작업을 실행한 뒤, 관리자가 그 신청을 승인한다 | 자동 취소 상태가 되고, 승인은 거절된다 (409 `ALREADY_PROCESSED`) |
| 자동취소-2 | 지금 시작하는 신청, 5분 뒤 시작하는 신청, 모레 0시에 시작하는 신청이 승인 대기 중이다 | 자동 취소 작업을 실행한다 | 지금 시작하는 신청만 자동 취소되고, 나머지는 승인 대기 그대로다 |
| 자동취소-3 | 시작 시각이 지난 확정 예약이 있다 | 자동 취소 작업을 실행한다 | 확정 그대로다 |

## 9. 예약 취소

테스트 코드: `ReservationCancelApiTest`

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 취소-1 | 내 승인 대기 신청과 확정 예약이 있다 | 본인이 각각 취소한다. 이어서 다른 사람이 같은 시간을 신청한다 | 관리자 승인 없이 바로 취소되고, 다른 사람의 신청이 접수된다 |
| 취소-2 | 다른 사람의 예약과 없는 예약 번호가 있다 | 본인이 아닌 구성원이나 관리자가 본인 취소 기능으로 취소하고, 없는 예약도 취소한다 | 모두 찾을 수 없다고 응답한다 (404 `RESERVATION_NOT_FOUND`). 관리자는 사유를 적는 관리자 취소를 써야 한다 |
| 취소-3 | 시작 시각이 지난 내 예약이 있다 | 본인이 취소한다 | 거절된다 (409 `RESERVATION_ALREADY_STARTED`) |
| 취소-4 | 구성원의 확정된 예약이 있다 | 관리자가 사유를 적고 취소한 뒤, 그 시간을 직접 신청한다 | 관리자 취소 상태가 되고, 예약한 사람이 내 예약에서 사유를 본다. 관리자의 신청은 접수된다 |
| 취소-5 | 진행 중인 예약과 이미 끝난 예약이 있다 | 관리자가 각각 사유를 적고 취소한다 | 진행 중인 예약은 취소되고, 끝난 예약은 거절된다 (409 `RESERVATION_ALREADY_ENDED`) |
| 취소-6 | 구성원의 확정된 예약이 있다 | 관리자가 공백 사유로 취소하고, 구성원이 관리자 취소를 요청하고, 관리자가 없는 예약을 취소한다 | 차례로 400 `INVALID_INPUT`, 403 `ACCESS_DENIED`, 404 `RESERVATION_NOT_FOUND`로 거절된다 |
| 취소-7 | 승인 대기 신청과 본인이 이미 취소한 예약이 있다 | 관리자가 각각 취소한다 | 둘 다 거절된다 (409 `RESERVATION_NOT_CONFIRMED`). 승인 대기 신청은 거절로 처리해야 한다 |
| 취소-8 | 본인이 취소한 예약, 거절된 신청, 관리자가 취소한 예약이 있다 | 본인이 각각 다시 취소하고 제목을 수정한다 | 모두 거절된다 (409 `RESERVATION_CLOSED`) |
| 취소-9 | 승인 대기 중인 신청이 있다 | 본인의 취소와 관리자의 승인을 동시에 요청한다 | 어느 쪽이 먼저 처리되어도 최종 상태는 취소다 |
| 취소-10 | 확정된 예약이 있다 | 본인의 취소와 관리자의 취소를 동시에 요청한다 | 하나만 처리되고 다른 하나는 거절된다 (409). 최종 상태는 처리된 쪽과 같다 |

## 10. 관리자 지정과 해제

테스트 코드: `AdminRoleApiTest`

모든 시나리오는 관리자가 첫 관리자 한 명뿐이고, 승인된 구성원이 한 명 있는 상태에서 시작한다.

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 관리자-1 | 구성원이 이미 로그인해 있다 | 관리자가 그 구성원을 관리자로 지정했다가 해제한다 | 다시 로그인하지 않아도 지정하면 바로 관리자 기능을 쓸 수 있고, 해제하면 바로 쓸 수 없다 (403 `ACCESS_DENIED`) |
| 관리자-2 | 관리자가 한 명뿐이다 | 그 관리자를 해제한다. 다른 구성원을 관리자로 지정한 뒤 다시 해제하고, 남은 한 명도 해제한다 | 혼자일 때는 거절되고 (409 `LAST_ADMIN`), 다른 관리자가 있으면 해제된다. 남은 한 명은 다시 해제할 수 없다 |
| 관리자-3 | 관리자가 한 명뿐이다 | 그 관리자를 비활성화한다. 다른 관리자를 지정했다가 비활성화한 뒤, 첫 관리자를 해제한다 | 둘 다 거절된다 (409 `LAST_ADMIN`). 비활성화된 관리자는 남은 관리자로 세지 않는다 |
| 관리자-4 | 관리자가 두 명이다 | 두 관리자가 서로를 동시에 해제한다 | 한 건만 성공하고, 관리자 한 명은 반드시 남는다 |
| 관리자-5 | 관리자가 아닌 구성원이 있다 | 그 구성원을 해제하고, 관리자로 두 번 지정한다 | 오류 없이 성공하고, 권한은 요청한 상태 그대로다 |
| 관리자-6 | 아직 승인받지 않은 구성원이 있다 | 관리자로 지정한다 | 거절된다 (409 `MEMBER_NOT_APPROVED`) |
| 관리자-7 | 없는 구성원 번호가 있다 | 관리자로 지정하고, 해제한다 | 둘 다 찾을 수 없다고 응답한다 (404 `MEMBER_NOT_FOUND`) |
| 관리자-8 | 관리자가 아닌 구성원으로 로그인했다 | 자신을 관리자로 지정하고, 첫 관리자를 해제한다 | 둘 다 권한이 없다고 응답한다 (403 `ACCESS_DENIED`) |

## 11. 계정 비활성화

테스트 코드: `MemberDeactivationApiTest`

모든 시나리오는 승인된 구성원이 로그인해 있는 상태에서 시작한다.

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 비활성화-1 | 로그인해 있는 구성원이 있다 | 관리자가 비활성화한다. 그 사람이 다시 로그인하고, 이미 받은 토큰으로 내 예약을 조회하고, 같은 이메일로 다시 가입한다 | 로그인은 403 `MEMBER_DEACTIVATED`, 이미 받은 토큰은 401 `LOGIN_REQUIRED`, 재가입은 409 `DUPLICATE_EMAIL`로 모두 막힌다 |
| 비활성화-2 | 구성원에게 시작 전인 승인 대기 신청과 확정 예약이 있다 | 관리자가 비활성화한다. 이어서 다른 사람이 같은 시간을 신청한다 | 둘 다 자동 취소되고, 다른 사람의 신청이 접수된다 |
| 비활성화-3 | 구성원의 이미 시작한 예약, 본인이 취소한 예약, 그리고 다른 사람의 예약이 있다 | 관리자가 그 구성원을 비활성화한다 | 세 예약의 상태가 모두 그대로다 |
| 비활성화-4 | 구성원에게 지금 시작하는 예약과 5분 뒤 시작하는 예약이 있다 | 관리자가 비활성화한다 | 지금 시작하는 예약은 확정 그대로이고, 5분 뒤 예약만 자동 취소된다 |
| 비활성화-5 | 구성원이 예약을 신청하려고 한다 | 서로 다른 날짜의 예약 신청 8건과 비활성화를 동시에 요청한다 | 비활성화가 성공하고, 그 구성원의 승인 대기나 확정 예약이 하나도 남지 않는다 |
| 비활성화-6 | 승인받지 않은 구성원, 없는 구성원 번호, 이미 비활성화된 구성원이 있다 | 관리자가 각각 비활성화한다 | 없는 구성원은 404 `MEMBER_NOT_FOUND`, 나머지는 409 `MEMBER_NOT_APPROVED`로 거절된다 |
| 비활성화-7 | 관리자가 아닌 구성원으로 로그인했다 | 계정 비활성화를 요청한다 | 권한이 없다고 응답한다 (403 `ACCESS_DENIED`) |

## 12. 임시 비밀번호와 비밀번호 변경

테스트 코드: `PasswordApiTest`

모든 시나리오는 승인된 구성원이 로그인해 있는 상태에서 시작한다.

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 비밀번호-1 | 구성원이 비밀번호를 잊었다 | 관리자가 임시 비밀번호를 발급한다. 구성원이 그 비밀번호로 로그인해 새 비밀번호로 바꾼다 | 발급하면 이전 비밀번호로 로그인할 수 없다. 바꾼 뒤에는 새 비밀번호로만 로그인되고, 임시 비밀번호는 쓸 수 없다 |
| 비밀번호-2 | 승인된 구성원이 있다 | 관리자가 임시 비밀번호를 두 번 발급한다 | 두 비밀번호가 서로 다르고, 나중에 받은 것만 로그인된다 |
| 비밀번호-3 | 승인받지 않은 구성원, 없는 구성원 번호, 비활성화된 구성원이 있다 | 관리자가 각각 임시 비밀번호를 발급한다 | 없는 구성원은 404 `MEMBER_NOT_FOUND`, 나머지는 409 `MEMBER_NOT_APPROVED`로 거절된다 |
| 비밀번호-4 | 관리자가 아닌 구성원으로 로그인했다 | 임시 비밀번호 발급을 요청한다 | 권한이 없다고 응답하고 (403 `ACCESS_DENIED`), 원래 비밀번호로 계속 로그인된다 |
| 비밀번호-5 | 현재 비밀번호를 틀리게 적었다. 너무 긴 값(73자)도 포함한다 | 비밀번호를 바꾼다 | 거절되고 (400 `WRONG_PASSWORD`), 원래 비밀번호가 유지된다 |
| 비밀번호-6 | 새 비밀번호가 8자보다 짧거나, 공백뿐이거나, 73자다 | 각각 비밀번호를 바꾼다 | 짧거나 공백이면 400 `INVALID_INPUT`, 73자면 400 `PASSWORD_TOO_LONG`으로 거절된다 |
| 비밀번호-7 | 현재 비밀번호를 알고 있다 | 서로 다른 새 비밀번호로 바꾸는 요청 2건을 동시에 보낸다 | 1건만 처리되고, 다른 1건은 거절된다 (400) |
| 비밀번호-8 | 로그인하지 않았다 | 비밀번호를 바꾼다 | 로그인이 필요하다고 응답한다 (401 `LOGIN_REQUIRED`) |

## 13. 내 정보 조회

테스트 코드: `MyInfoApiTest`

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 내정보-1 | 승인된 구성원으로 로그인했다 | 내 정보를 조회한다 | 자신의 이메일, 이름, 구성원 권한, 승인 상태가 나온다. 응답에 비밀번호 해시가 들어 있지 않다 |
| 내정보-2 | 첫 관리자로 로그인했다 | 내 정보를 조회한다 | 자신의 이메일과 관리자 권한이 나온다 |
| 내정보-3 | 로그인하지 않았다 | 내 정보를 조회한다 | 로그인이 필요하다고 응답한다 (401 `LOGIN_REQUIRED`) |

## 14. 서버 실행과 API 문서

테스트 코드: `OfficeMeetingApplicationTests`, `ApiDocsTest`

화면 개발자와 운영에 필요한 부분을 확인한다. 공통-2부터는 `ApiDocsTest`의 시나리오다.

| 번호 | 상황 | 행동 | 기대 결과 |
|---|---|---|---|
| 공통-1 | 테스트용 데이터베이스가 켜져 있다 | 서버를 켠다 | 테스트용 PostgreSQL 17에 연결되고, 데이터베이스 변경 SQL이 모두 적용되어 있다 |
| 공통-2 | 로그인하지 않았다 | API 명세와 Swagger 화면을 연다 | 둘 다 볼 수 있고, 명세에 가입, 로그인, 가입 승인 API가 있다 |
| 공통-3 | API 명세가 있다 | 인증 표시를 확인한다 | 기본으로 토큰이 필요하다고 표시되고, 가입과 로그인은 필요 없다고 표시된다 |
| 공통-4 | API 명세가 있다 | 가입 API의 오류 응답을 확인한다 | 오류 종류, 이유, 항목별 오류가 설명되어 있다 |
| 공통-5 | API 명세가 있다 | 가입, 로그인, 장소 상세, 구성원 목록, 가입 승인 API의 응답 목록을 확인한다 | API마다 실제로 나올 수 있는 상태 코드만 있고, 가입, 로그인, 장소 상세, 구성원 목록은 해당하는 오류 종류도 적혀 있다 |

## 아직 자동 테스트가 없는 요구사항

`docs/requirements.md`와 비교했을 때 자동 테스트로 확인하지 않는 부분이다. 구현이 없다는 뜻이 아니라, 테스트로 확인된 것이 아니라는 뜻이다.

| 요구사항 | 지금 확인하는 것 | 확인하지 않는 것 |
|---|---|---|
| 2.2 최대 시간이 없는 장소는 그날 안에서 제한이 없다 | 최대 시간이 있는 장소의 제한 | 제한 없이 길게 신청되는지. 최대 시간이 없는 장소는 점검 중인 아테나뿐이라 지금 데이터로는 신청할 수 없다 |
| 2.2 먼 날짜와 신청 건수를 제한하지 않는다 | 제한 없음을 따로 확인하지 않는다 | 아주 먼 날짜나 많은 건수의 신청이 접수되는지 |
| 2.2, 2.3, 2.4 시작 전까지만 수정, 승인, 본인 취소를 할 수 있다 | 1년 전 날짜로 옮긴 예약에서 막히는지 | 시작 시각 바로 앞뒤의 경계 |
| 2.3 시작 시각까지 처리되지 않으면 자동으로 취소된다 | 자동 취소 작업을 직접 실행했을 때의 결과 | 작업이 1분마다 저절로 실행되는지. 테스트에서는 예약 실행을 꺼 둔다 |
| 2.3 관리자는 누구나 신청을 처리할 수 있다 | 첫 관리자의 승인과 거절, 새로 지정된 관리자의 대기 목록 조회 | 새로 지정된 관리자의 승인과 거절 |
| 2.1 비활성화는 되돌리지 않는다 | 비활성화된 이메일로 재가입할 수 없는지 | 비활성화된 계정을 관리자가 다시 승인하려 할 때 막히는지 |
| 2.7 취소된 예약은 시간을 차지하지 않는다 | 취소된 시간을 다시 신청할 수 있는지, 거절된 신청이 시간표에서 빠지는지 | 취소, 관리자 취소, 자동 취소된 예약이 시간표에서 빠지는지 |
| 2.1 승인된 구성원만 사용할 수 있다 | 로그인하지 않은 장소 조회, 비밀번호 변경, 내 정보 조회, 가입 대기 목록 조회가 막히는지 | 로그인하지 않은 예약 신청, 시간표, 내 예약, 예약 취소가 막히는지 |

## 부록: 시나리오와 테스트 코드 연결

| 번호 | 테스트 클래스 | 테스트 메서드 |
|---|---|---|
| 가입-1 | `SignUpApiTest` | `signUpWithCompanyEmail` |
| 가입-2 | `SignUpApiTest` | `rejectOtherDomains` |
| 가입-3 | `SignUpApiTest` | `passwordLength` |
| 가입-4 | `SignUpApiTest` | `passwordTooLongForBcrypt` |
| 가입-5 | `SignUpApiTest` | `invalidEmailFormat` |
| 가입-6 | `SignUpApiTest` | `requiredFields` |
| 가입-7 | `SignUpApiTest` | `concurrentSignUp` |
| 가입-8 | `SignUpApiTest` | `duplicateEmail` |
| 로그인-1 | `LoginApiTest` | `firstAdminLogsIn` |
| 로그인-2 | `LoginApiTest` | `emailIsCaseInsensitive` |
| 로그인-3 | `LoginApiTest` | `wrongEmailAndWrongPasswordLookTheSame` |
| 로그인-4 | `LoginApiTest` | `pendingMemberCannotLogIn` |
| 로그인-5 | `LoginApiTest` | `missingOrForgedToken` |
| 로그인-6 | `LoginApiTest` | `malformedRequest` |
| 로그인-7 | `LoginApiTest` | `expiredToken` |
| 가입승인-1 | `MemberApprovalApiTest` | `approve` |
| 가입승인-2 | `MemberApprovalApiTest` | `rejectThenSignUpAgain` |
| 가입승인-3 | `MemberApprovalApiTest` | `alreadyProcessed` |
| 가입승인-4 | `MemberApprovalApiTest` | `concurrentApproveAndReject` |
| 가입승인-5 | `MemberApprovalApiTest` | `approvedMemberCannotSignUpAgain` |
| 가입승인-6 | `MemberApprovalApiTest` | `unknownMember` |
| 가입승인-7 | `MemberApprovalApiTest` | `invalidStatus` |
| 가입승인-8 | `MemberApprovalApiTest` | `memberCannotUseAdminApi` |
| 장소-1 | `PlaceApiTest` | `listMatchesProvidedJson` |
| 장소-2 | `PlaceApiTest` | `search` |
| 장소-3 | `PlaceApiTest` | `invalidConditions` |
| 장소-4 | `PlaceApiTest` | `detail` |
| 장소-5 | `PlaceApiTest` | `unknownPlace` |
| 장소-6 | `PlaceApiTest` | `loginRequired` |
| 신청-1 | `ReservationRequestApiTest` | `confirmedImmediately` |
| 신청-2 | `ReservationRequestApiTest` | `pendingHoldsTime` |
| 신청-3 | `ReservationRequestApiTest` | `overlapping` |
| 신청-4 | `ReservationRequestApiTest` | `notOverlapping` |
| 신청-5 | `ReservationRequestApiTest` | `concurrentRequests` |
| 신청-6 | `ReservationRequestApiTest` | `endsAtMidnight` |
| 신청-7 | `ReservationRequestApiTest` | `maxBookingMinutes` |
| 신청-8 | `ReservationRequestApiTest` | `operatingHours` |
| 신청-9 | `ReservationRequestApiTest` | `unavailablePlace` |
| 신청-10 | `ReservationRequestApiTest` | `pastTime` |
| 신청-11 | `ReservationRequestApiTest` | `endNotAfterStart` |
| 신청-12 | `ReservationRequestApiTest` | `invalidTime` |
| 신청-13 | `ReservationRequestApiTest` | `titleRequired` |
| 신청-14 | `ReservationRequestApiTest` | `savesDescription` |
| 조회-1 | `ReservationViewApiTest` | `timetable` |
| 조회-2 | `ReservationViewApiTest` | `titleIsVisibleToOwnerAndAdmin` |
| 조회-3 | `ReservationViewApiTest` | `rejectedIsHidden` |
| 조회-4 | `ReservationViewApiTest` | `invalidTimetable` |
| 조회-5 | `ReservationViewApiTest` | `myReservations` |
| 조회-6 | `ReservationViewApiTest` | `editDetails` |
| 조회-7 | `ReservationViewApiTest` | `cannotEdit` |
| 조회-8 | `ReservationViewApiTest` | `cannotEditAfterStart` |
| 승인-1 | `ReservationApprovalApiTest` | `approve` |
| 승인-2 | `ReservationApprovalApiTest` | `approveOwn` |
| 승인-3 | `ReservationApprovalApiTest` | `reject` |
| 승인-4 | `ReservationApprovalApiTest` | `rejectWithoutReason` |
| 승인-5 | `ReservationApprovalApiTest` | `alreadyProcessed` |
| 승인-6 | `ReservationApprovalApiTest` | `concurrentApproveAndReject` |
| 승인-7 | `ReservationApprovalApiTest` | `concurrentApproveAndEdit` |
| 승인-8 | `ReservationApprovalApiTest` | `alreadyStarted` |
| 승인-9 | `ReservationApprovalApiTest` | `pendingList` |
| 승인-10 | `ReservationApprovalApiTest` | `adminOnly` |
| 자동취소-1 | `ReservationAutoCancelTest` | `cancelsExpired` |
| 자동취소-2 | `ReservationAutoCancelTest` | `cancelsOnlyStartedToday` |
| 자동취소-3 | `ReservationAutoCancelTest` | `keepsConfirmed` |
| 취소-1 | `ReservationCancelApiTest` | `cancelOwn` |
| 취소-2 | `ReservationCancelApiTest` | `cannotCancelOthers` |
| 취소-3 | `ReservationCancelApiTest` | `cannotCancelAfterStart` |
| 취소-4 | `ReservationCancelApiTest` | `cancelByAdmin` |
| 취소-5 | `ReservationCancelApiTest` | `cancelOngoingByAdmin` |
| 취소-6 | `ReservationCancelApiTest` | `adminCancelNeedsReasonAndRole` |
| 취소-7 | `ReservationCancelApiTest` | `adminCancelsOnlyConfirmed` |
| 취소-8 | `ReservationCancelApiTest` | `closedReservation` |
| 취소-9 | `ReservationCancelApiTest` | `concurrentApproveAndCancel` |
| 취소-10 | `ReservationCancelApiTest` | `concurrentCancels` |
| 관리자-1 | `AdminRoleApiTest` | `grantAndRevoke` |
| 관리자-2 | `AdminRoleApiTest` | `lastAdmin` |
| 관리자-3 | `AdminRoleApiTest` | `deactivateAdmin` |
| 관리자-4 | `AdminRoleApiTest` | `concurrentRevokes` |
| 관리자-5 | `AdminRoleApiTest` | `alreadyInRole` |
| 관리자-6 | `AdminRoleApiTest` | `pendingMember` |
| 관리자-7 | `AdminRoleApiTest` | `unknownMember` |
| 관리자-8 | `AdminRoleApiTest` | `memberCannotChangeRole` |
| 비활성화-1 | `MemberDeactivationApiTest` | `blocksAccount` |
| 비활성화-2 | `MemberDeactivationApiTest` | `cancelsUpcomingReservations` |
| 비활성화-3 | `MemberDeactivationApiTest` | `keepsOtherReservations` |
| 비활성화-4 | `MemberDeactivationApiTest` | `cancelsOnlyNotStartedToday` |
| 비활성화-5 | `MemberDeactivationApiTest` | `concurrentReserveAndDeactivate` |
| 비활성화-6 | `MemberDeactivationApiTest` | `onlyApproved` |
| 비활성화-7 | `MemberDeactivationApiTest` | `memberCannotDeactivate` |
| 비밀번호-1 | `PasswordApiTest` | `issueThenChange` |
| 비밀번호-2 | `PasswordApiTest` | `issueAgain` |
| 비밀번호-3 | `PasswordApiTest` | `issueOnlyToApproved` |
| 비밀번호-4 | `PasswordApiTest` | `memberCannotIssue` |
| 비밀번호-5 | `PasswordApiTest` | `wrongCurrentPassword` |
| 비밀번호-6 | `PasswordApiTest` | `newPasswordRules` |
| 비밀번호-7 | `PasswordApiTest` | `concurrentChanges` |
| 비밀번호-8 | `PasswordApiTest` | `loginRequired` |
| 내정보-1 | `MyInfoApiTest` | `member` |
| 내정보-2 | `MyInfoApiTest` | `admin` |
| 내정보-3 | `MyInfoApiTest` | `withoutLogin` |
| 공통-1 | `OfficeMeetingApplicationTests` | `startsWithTestDatabaseAndFlyway` |
| 공통-2 | `ApiDocsTest` | `docsArePublic` |
| 공통-3 | `ApiDocsTest` | `docsShowWhichApiNeedsToken` |
| 공통-4 | `ApiDocsTest` | `docsDescribeErrorFormat` |
| 공통-5 | `ApiDocsTest` | `docsCombineCommonAndBusinessErrors` |
