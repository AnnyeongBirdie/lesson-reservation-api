# 수업 예약 API (lesson-reservation-api)

![test](https://github.com/AnnyeongBirdie/lesson-reservation-api/actions/workflows/test.yml/badge.svg)

1:1 영어 수업(화상영어·전화영어)의 **예약, 취소, 일정 변경, 예약 차단**을 관리하는 REST API입니다.
제가 실제로 운영하는 수업의 규칙을 그대로 코드와 테스트로 옮겼습니다.

## 왜 만들었나

지금까지 수업 일정과 출석을 스프레드시트로 관리했습니다. 취소, 무단 결석, 강사 사정 결강, 이월이 모두 **비고 칸의 자유 글**에 섞여 있어서 세거나 찾을 수 없었고, 출석 증빙이나 환불 판단을 할 때마다 기억에 의존해야 했습니다. 이 프로젝트는 그 규칙을 **검사할 수 있는 코드**로 바꾸는 것에서 시작했습니다.

## 실행 화면

로컬(Mac)에서 `./gradlew bootTestRun`으로 띄운 앱(MySQL 8.4 컨테이너)에 Postman으로 호출한 화면입니다.

| 예약 후 빈 시간 (10분 간격 반영) | 예약 차단 반영 (이유는 숨김) |
|---|---|
| ![빈 시간: 09:00–09:45 수업 뒤 첫 시작은 10:00](docs/images/01-slots-buffer.png) | ![빈 시간: 09:00–11:30 차단 뒤 첫 시작은 11:30](docs/images/02-slots-block.png) |

| 통일된 오류 응답 | 수업 이력 |
|---|---|
| ![09:05 예약 → 400 INVALID_START_TIME](docs/images/03-error-response.png) | ![이력: BOOKED → CANCELLED, 사유 기록](docs/images/04-lesson-history.png) |

## 비즈니스 규칙

모든 시각은 **한국 시간(Asia/Seoul)** 기준입니다. 해외에서 다른 시간대로 요청해도 서울 시간으로 바꿔서 판단합니다.

| 규칙 | 내용 |
|---|---|
| 예약 가능 시간 | 평일, 운영자가 정한 시간대 안에서만. 수업이 끝나는 시각까지 그 안에 있어야 함 |
| 수업 종류 | 화상영어 45분, 전화영어 20분·30분 |
| 시작 시각 | 10분 단위 |
| 수업 간격 | 수업과 수업 사이 10분 (앞 수업 마무리, 다음 수업 준비) |
| 마감 | **수업 전날 18:00까지(포함)** 예약·취소·일정 변경. "하루 전", "24시간 전"은 해석이 갈려서 쓰지 않음 |
| 취소와 차감 | 마감 전 학생 취소 → 차감 없음 / 마감 후 학생 취소 → 차감 / 강사 사정 취소 → 항상 차감 없음 |
| 시작한 수업 | 취소 불가. 결과는 관리자가 완료 또는 무단 결석(차감)으로 표시 |
| 예약 차단 | 운영자가 특정 시간을 막을 수 있음. 학생에게는 이유 없이 "예약할 수 없는 시간"으로만 보임. 기존 예약과 겹치면 거절하거나, 강사 사정으로 일괄 취소 |
| 기록 | 수업을 지우지 않고 상태만 바꾸며, 모든 변경을 이력으로 남김. 회차 번호와 남은 회차는 저장하지 않고 계산 |

## API

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `/api/slots?date=&lessonType=` | 빈 시간 조회 |
| POST | `/api/lessons` | 예약 |
| GET | `/api/lessons/{id}` | 수업 조회 |
| PATCH | `/api/lessons/{id}/cancel` | 취소 (학생/강사 사정, 사유) |
| PATCH | `/api/lessons/{id}/reschedule` | 일정 변경 (마감 전, 차감 없음) |
| POST | `/api/admin/students` | 학생 등록 (관리자) |
| POST | `/api/admin/enrollments` | 수강 등록 (관리자) |
| PATCH | `/api/admin/lessons/{id}/complete` | 완료 표시 (관리자) |
| PATCH | `/api/admin/lessons/{id}/no-show` | 무단 결석 표시 (관리자) |
| GET | `/api/admin/lessons/{id}/history` | 수업 이력 (관리자) |
| POST / GET / DELETE | `/api/admin/blocked-periods` | 예약 차단 (관리자) |

오류 응답은 한 가지 형식입니다: `{ "code": "LESSON_OVERLAP", "message": "..." }`
(400 요청 값이 잘못됨 / 404 대상이나 주소 없음 / 405 지원하지 않는 메서드, `Allow` 헤더로 가능한 메서드 안내 / 409 값은 맞지만 지금 상태와 충돌)

## 기술 스택

Java 21 · Spring Boot 4.2 · Spring Data JPA (Hibernate) · MySQL 8.4 · Gradle · JUnit 5 · Testcontainers · GitHub Actions

## 테스트와 검증

- **테스트 94개** (2026-12-04 기준). 로컬과 GitHub Actions에서 모두 통과.
- 테스트도 **실제와 같은 MySQL 8.4**에서 돕니다 (Testcontainers). 배포 서버의 MySQL 버전에 맞춰 이미지를 고정했습니다.
- CI 서버의 시간대는 UTC입니다. 마감 계산이 서버 시간대에 흔들리지 않는다는 것을 UTC 환경에서 확인합니다.
- 경계값을 테스트합니다: 마감 18:00:00 허용 / 18:00:01 거절, 수업 간격 딱 10분 허용 / 5분 거절, 자정을 넘기는 수업 등.
- **돌연변이 실험**: 코드를 일부러 틀리게 바꿔서 해당 테스트가 정말 실패하는지 확인했습니다 (서버 시간대 의존, 자정 방어 제거, 예약 차단에 간격 추가, 405 응답의 `Allow` 헤더 제거, 동시 예약 잠금 제거·잠금 위치 이동).
- 빈 시간 조회와 예약 검사는 같은 규칙 코드(`OverlapPolicy`)를 쓰고, **목록에 나온 모든 시각이 실제로 예약되는지** 테스트합니다.
- **동시 예약**: 서로 다른 학생 둘이 같은 시각을 동시에 예약하면 하나만 성공하는지 스레드 두 개로 테스트합니다 (10개 시각). 예약·일정 변경·예약 차단은 처음에 일정 잠금(`SELECT … FOR UPDATE`)을 얻고 하나씩 처리합니다. 잠금을 트랜잭션의 첫 읽기보다 뒤에 두면 다시 이중 예약이 되는 것도 확인했습니다.

## 배포

직접 구성한 개인 홈서버 `airserver`(Ubuntu Server)에서 운영합니다.

- systemd 서비스로 실행 (부팅 시 자동 시작, 실패 시 재시작, 앱 전용 계정 `lesson`, JVM 힙 최대 512MB `-Xmx512m`)
- 앱은 **Tailscale(VPN) 주소에서만** 열려 있고 인터넷에는 공개하지 않습니다.
- SSH는 키 로그인만 허용 (비밀번호·root 로그인 차단)
- DB 접속 정보는 서버의 root 전용 파일에만 있고 저장소에는 없습니다.

배포 서버에 Tailscale로 호출한 화면입니다 (Postman 환경 `airserver`, 주소는 변수로 가림).

![배포 서버의 빈 시간 조회: 200 OK](docs/images/05-airserver-slots.png)

서버에서 서비스 상태와 설정을 확인한 화면입니다 (2026.12.3, 11.28 배포 후 4일째 실행 중).

![systemctl status: active (running), enabled / Restart=on-failure, User=lesson](docs/images/06-airserver-systemctl-status.png)

## AI와 함께 개발한 방식

AI(Claude)와 함께 만들었고, **AI가 제안한 코드를 그대로 쓰지 않고 이해하고 검토한 과정** 중 대표 사례 여섯 개를 [`docs/AI_REVIEW.md`](docs/AI_REVIEW.md)에 정리했습니다.
AI가 쓴 테스트의 기대값이 틀린 경우, 테스트가 실제로는 버그를 잡지 못하는 경우, "BUILD SUCCESSFUL"인데 테스트가 실행되지 않은 경우 등을 직접 찾아 고친 과정이 들어 있습니다.

## 알려진 한계와 다음 단계

- **보강 요청·승인**: 설계 완료, 구현 예정 (후보 1–3개, 최대 3차, 강사 승인, 승인 시점 재검사)
- 교습비 반환 계산: 설계 완료, 구현 예정
- 동시성 테스트는 예약 생성만 있음 (일정 변경·예약 차단은 같은 잠금을 쓰지만 동시 요청 테스트는 아직 없음)
- 로그인·권한 없음: 관리자 API는 경로로만 구분 (서버가 Tailscale 전용이라 실제 사용자는 강사 한 명)
- DB 스키마는 `ddl-auto: update` → Flyway 마이그레이션으로 바꿀 예정

## 직접 실행하기

Docker가 필요합니다 (테스트와 로컬 실행에서 MySQL 컨테이너를 띄움).

```bash
./gradlew test          # 테스트
./gradlew bootTestRun   # MySQL 컨테이너와 함께 로컬 실행 (http://localhost:8080)
```

커밋 메시지는 [Conventional Commits](https://www.conventionalcommits.org/)를 따릅니다 (`feat`, `fix`, `test`, `docs`, `build`, `ci`, `chore`).
