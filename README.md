# MONEY IF

> 모아와 함께, 더 나은 저축과 소비를

매달 저축을 기록하면 캐릭터 '모아'가 자라고, 큰 소비를 하기 전에 저축이 깨지는지 알려주는 서비스입니다.

MONEY IF의 백엔드 저장소입니다. 현재 초기 프로젝트와 공통 코드가 구성되어 있으며, 아래 주요 기능은 개발 예정 범위입니다.

## 대상 사용자

- 메인: 자유 저축이 있는 20대
- 서브: 저축 계획은 없지만 잔액을 지키고 싶은 사용자

## 주요 기능

| 영역 | 기능 |
| --- | --- |
| 홈 | 모아의 집, 지킴률에 따른 성장·상태 변화, 도토리 보상, 회복 미션·나무집 꾸미기 |
| 저축 | 월 저축 목표·예정일 설정, 저축 기록·취소, 지킴률 계산, 월간 정산 |
| 상담 | 안전·저축 침범·마지노선 침범·잔고 부족의 4가지 판정, 날짜별 잔액 그래프, 대안 비교, 살래·미룰래·안 살래 결정 저장 |
| 인증 | 카카오·이메일 로그인, 이메일 인증번호 확인·가입, 필수 약관 동의, 로그아웃 |
| 내 정보 | 저축·결정 기록 조회, 재정 프로필·예정지출·저축 목표 관리, 설정·회원 탈퇴, 계좌 연결 |
| 알림 | 정산·미룬 결정·저축 리마인드 등 우선순위에 따른 웹 푸시·이메일 알림 |

소비 판정에 필요한 날짜별 잔액과 한도, 지킴률·경험치·보상 등 **숫자는 모두 서버에서 계산**합니다. AI는 고민 문장에서 항목·금액·날짜를 추출하고 서버의 계산 결과를 설명합니다. AI 설명의 숫자가 서버 값과 다르면 정해진 문구로 대체합니다.

## 기술 스택

- Java 21, Spring Boot 4.2.1
- Spring Data JPA
- MySQL
- Gradle
- Swagger UI

## 시작하기

JDK 21과 실행 중인 MySQL이 필요합니다. Gradle은 저장소에 포함된 Wrapper를 사용합니다.

### 데이터베이스 준비

MySQL에서 데이터베이스를 생성합니다.

```sql
CREATE DATABASE moneyif CHARACTER SET utf8mb4;
```

### 환경변수

로컬 개발에 필요한 값입니다.

| 이름 | 설명 | 예시 |
| --- | --- | --- |
| `DB_URL` | MySQL JDBC 접속 주소 | `jdbc:mysql://localhost:3306/moneyif` |
| `DB_USER` | MySQL 사용자명 | `root` |
| `DB_PW` | MySQL 비밀번호 | 본인 계정의 비밀번호 |
| `JWT_SECRET` | JWT 서명 키. **32바이트 이상** | `openssl rand -base64 48`로 생성 |
| `COOKIE_SECURE` | 리프레시 토큰 쿠키를 HTTPS 전용으로 할지 | 로컬은 `false` |

`JWT_SECRET`은 사람마다 달라도 됩니다. 로컬끼리 토큰을 주고받을 일이 없습니다. 값이 없거나 짧으면 서버가 기동하지 않고 안내 메시지를 띄웁니다.

`COOKIE_SECURE`는 **로컬에서 반드시 `false`로 두어야 합니다.** 리프레시 토큰은 HttpOnly 쿠키로 나가는데, 기본값인 `true`면 HTTPS에서만 쿠키가 오갑니다. 로컬은 `http://localhost`라 브라우저가 쿠키를 저장하지 않아 **로그인은 성공하는데 로그인이 유지되지 않는** 상태가 됩니다. 기본값을 `true`로 둔 것은 배포에서 설정을 깜빡했을 때 보안이 약해지는 쪽이 아니라 로컬에서 눈에 띄게 동작하지 않는 쪽으로 틀어지게 하기 위해서입니다.

IntelliJ의 **Run → Edit Configurations → MoneyifApplication → Environment variables**에 입력합니다.

```text
DB_URL=jdbc:mysql://localhost:3306/moneyif;DB_USER=root;DB_PW=본인비밀번호;JWT_SECRET=생성한키;COOKIE_SECURE=false
```

#### 메일 발송 (선택)

**로컬 개발에는 설정하지 않아도 됩니다.** 값이 없으면 메일을 보내지 않고 내용을 로그에 출력하므로, 인증번호를 로그에서 확인하면 됩니다.

| 이름 | 설명 | 기본값 |
| --- | --- | --- |
| `RESEND_API_KEY` | Resend API 키. 없으면 로그 출력 | 없음 |
| `MAIL_FROM` | 보내는 주소 | `onboarding@resend.dev` |

환경변수를 저장하고 `MoneyifApplication`을 실행합니다. DB 이름을 변경했다면 `DB_URL`의 마지막 경로도 동일하게 맞춥니다.

터미널에서 실행할 경우 해당 터미널에도 환경변수를 설정해야 합니다. `application.yaml`은 환경변수를 참조하며, 실제 접속 정보는 커밋하지 않습니다.

### 배포 설정

배포 환경에서는 **`SPRING_PROFILES_ACTIVE=prod`를 반드시 설정해야 합니다.**

```text
SPRING_PROFILES_ACTIVE=prod
```

이 값이 있어야 안전장치가 동작합니다.

| | `prod` 설정함 | `prod` 설정 안 함 |
| --- | --- | --- |
| `RESEND_API_KEY` 있음 | 정상 발송 | 정상 발송 |
| `RESEND_API_KEY` 없음 | **기동 실패** (의도된 동작) | 인증번호가 로그에 출력됨 ⚠️ |

인증번호를 로그로 출력하는 동작은 로컬 개발용입니다. `prod`를 빠뜨린 채 배포하면 **사용자의 인증번호가 서버 로그에 그대로 남습니다.** 배포 설정에서 이 환경변수를 가장 먼저 확인해주세요.

배포에 필요한 환경변수는 다음과 같습니다.

| 이름 | 필수 |
| --- | --- |
| `SPRING_PROFILES_ACTIVE=prod` | 필수 |
| `DB_URL`, `DB_USER`, `DB_PW` | 필수 |
| `JWT_SECRET` | 필수 |
| `RESEND_API_KEY` | 필수 (없으면 기동 실패) |
| `MAIL_FROM` | 선택. 도메인 구매 후 변경 |
| `COOKIE_SECURE` | 선택. 기본값 `true`가 배포에 맞는 값이라 넣지 않아도 됨 |

### 명령어

Windows PowerShell 기준입니다.

| 명령어 | 설명 |
| --- | --- |
| `.\gradlew.bat bootRun` | 서버 실행 |
| `.\gradlew.bat build` | 테스트 및 빌드 |
| `.\gradlew.bat test` | 테스트 실행 |
| `.\gradlew.bat clean` | 빌드 결과물 삭제 |

macOS/Linux에서는 `./gradlew`를 사용합니다. 현재 `@SpringBootTest`는 MySQL 연결을 사용하므로 테스트할 때도 DB 환경변수와 실행 중인 MySQL이 필요합니다.

기본 서버 주소는 `http://localhost:8080`입니다. 로그에 `Started MoneyifApplication`이 출력되면 정상 기동된 상태입니다.

### API 문서

서버 실행 후 아래 주소에서 확인할 수 있습니다.

- [Swagger UI](http://localhost:8080/swagger-ui/index.html)

## 폴더 구조

```text
src/
  main/
    java/com/umc/moneyif/
      MoneyifApplication.java
      domain/                  # 도메인별 기능 코드
      global/
        config/                # 웹 공통 설정
        constant/              # 공통 상수
        entity/                # 생성·수정 시간 공통 엔티티
        exception/             # 공통 예외와 전역 예외 처리
        response/              # 성공·실패 응답
          code/                # 응답 코드
    resources/
      application.yaml
  test/                        # 테스트 코드
```

## 팀

| 역할 | 이름 |
| --- | --- |
| BE | 제리 ([jmyoo0512](https://github.com/jmyoo0512)) |
| BE | 제포 ([jehopark04](https://github.com/jehopark04)) |
| BE | 리오 ([wlstjlee](https://github.com/wlstjlee)) |

## 링크

- 배포: 예정
- [프론트엔드 저장소](https://github.com/MONEY-IF/MONEY-IF-FE)
- API 주소: 예정
- [Figma](https://www.figma.com/design/YwEJ83fQmvoeZgtFsxWuCV)

## 협업 규칙

이슈 → 브랜치 → 커밋 → PR 순서로 작업합니다. 기능 브랜치는 `dev`에서 분기하고, 리뷰 후 `dev`로 Squash merge합니다. 배포 시 `dev` → `main` PR을 Merge commit으로 반영합니다.

자세한 내용은 [CONTRIBUTING.md](CONTRIBUTING.md)를 확인하세요.
