# Venue Booking

장소 대여 서비스용 고객/운영 웹앱의 초기 실행 버전입니다.  
`Spring Boot + Thymeleaf + JPA + Spring Security` 조합으로 고객 예약, 관리자 운영, 예약 가격 계산, 취소 수수료 규칙, DB 기반 로그인까지 연결했습니다.

## 포함된 범위

- 비로그인 사용자의 공간 조회
- 로그인 사용자의 예약 생성, 내 예약 조회, 예약 취소
- 영업장 관리자용 대시보드
- 시스템 운영자용 전체 대시보드
- 최소 이용 시간, 10분 단위 추가 요금, 시간 구간별 할인 계산
- 예약 1시간 전까지 무료 취소, 이후 취소 수수료 계산
- DB 기반 사용자 로그인

## 기술 선택

- Java 17
- Spring Boot 3.4.13
- Thymeleaf
- Spring Security
- Spring Data JPA
- H2 기본 개발 프로필
- MariaDB 운영형 프로필
- PostgreSQL 운영형 프로필

기본 실행은 빠른 확인용으로 `H2`를 사용하고, 실제 DB 확인은 `mariadb` 또는 `postgres` 프로필로 전환하게 구성했습니다.

## 기본 로그인 계정

앱이 처음 뜰 때 샘플 데이터가 자동으로 들어갑니다.

- 고객: `customer@example.com` / `password`
- 영업장 관리자: `branch.admin@example.com` / `password`
- 운영자: `operator@example.com` / `password`

## 빠른 실행

현재 워크스페이스에는 Maven CLI가 설치되어 있지 않아 여기서 직접 실행 검증은 못 했습니다. IntelliJ 또는 로컬 Maven에서 아래 방식으로 실행하면 됩니다.

### H2로 실행

```bash
mvn spring-boot:run
```

### MariaDB로 실행

1. MariaDB에서 [database/setup-mariadb.sql](/D:/codex_workspace/database/setup-mariadb.sql)을 실행합니다.
2. IntelliJ 실행 구성이나 환경 변수에 아래 값을 넣습니다.

```text
SPRING_PROFILES_ACTIVE=mariadb
DB_URL=jdbc:mariadb://localhost:3306/venue_booking
DB_USERNAME=venue_app
DB_PASSWORD=venue_app_password
```

3. 앱을 실행합니다.

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=mariadb
```

### PostgreSQL로 실행

HeidiSQL 화면 기준 접속 정보는 아래처럼 반영했습니다.

- Host: `100.105.45.127`
- Port: `5432`
- User: `postgres`
- Database: `venue_booking` 기준

1. PostgreSQL 관리자 계정으로 [database/setup-postgres.sql](/D:/codex_workspace/database/setup-postgres.sql)을 실행합니다.
2. `venue_booking` 데이터베이스에 다시 접속한 뒤 [database/postgres/01_schema.sql](/D:/codex_workspace/database/postgres/01_schema.sql)을 실행합니다.
3. 데모 데이터도 넣고 싶다면 [database/postgres/02_seed_demo.sql](/D:/codex_workspace/database/postgres/02_seed_demo.sql)을 실행합니다.
4. IntelliJ 실행 구성이나 환경 변수에 아래 값을 넣습니다.

```text
SPRING_PROFILES_ACTIVE=postgres
DB_URL=jdbc:postgresql://100.105.45.127:5432/venue_booking?sslmode=disable&connectTimeout=10&socketTimeout=30
DB_USERNAME=postgres
DB_PASSWORD=여기에_직접_입력
APP_SEED_DEMO_DATA=false
```

5. 앱을 실행합니다.

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

## MariaDB 연결 메모

- 기본 접속 정보는 [application-mariadb.yml](/D:/codex_workspace/src/main/resources/application-mariadb.yml)에 환경 변수 형태로 잡아두었습니다.
- 테이블 생성은 현재 JPA의 `ddl-auto=update`가 담당합니다.
- 샘플 데이터 자동 생성이 필요 없으면 `APP_SEED_DEMO_DATA=false`로 실행하면 됩니다.

## PostgreSQL 연결 메모

- 기본 접속 정보는 [application-postgres.yml](/D:/codex_workspace/src/main/resources/application-postgres.yml)에 반영했습니다.
- 비밀번호는 코드에 고정하지 않고 `DB_PASSWORD` 환경 변수로 넣는 것을 권장합니다.
- HeidiSQL의 데이터베이스 칸이 비어 있었다면 `venue_booking`을 입력해서 접속하면 됩니다.
- SQL을 직접 적용한 뒤에는 `APP_SEED_DEMO_DATA=false`로 실행하면 앱 시드와 중복되지 않습니다.
- 현재 PostgreSQL용 명시적 테이블 구조는 [database/postgres/01_schema.sql](/D:/codex_workspace/database/postgres/01_schema.sql)에 있습니다.
- 기본 JDBC URL에는 `sslmode=disable`과 타임아웃 옵션을 넣었습니다.

## 현재 가정

- 비로그인 사용자는 조회만 가능하고 예약은 로그인 후 가능
- 예약은 시스템 체크를 통과하면 즉시 확정되고 결제도 완료된 것으로 처리
- 늦은 취소 수수료는 기본 20%로 두었고 설정값으로 조정 가능
- 영업 시간은 자정 넘김 없이 같은 날 안에서 처리
- 결제는 현재 데모 결제 성공으로 기록

## 다음 추천 단계

1. 실제 PG 결제 연동
2. 회원가입 및 비밀번호 변경
3. 예약 가능 시간표와 관리자 CRUD 확장
4. JPA 자동 스키마 대신 DB 마이그레이션 도입
