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

| 이름 | 설명 | 예시 |
| --- | --- | --- |
| `DB_URL` | MySQL JDBC 접속 주소 | `jdbc:mysql://localhost:3306/moneyif` |
| `DB_USER` | MySQL 사용자명 | `root` |
| `DB_PW` | MySQL 비밀번호 | 본인 계정의 비밀번호 |

IntelliJ의 **Run → Edit Configurations → MoneyifApplication → Environment variables**에 입력합니다.

```text
DB_URL=jdbc:mysql://localhost:3306/moneyif;DB_USER=root;DB_PW=본인비밀번호
```

환경변수를 저장하고 `MoneyifApplication`을 실행합니다. DB 이름을 변경했다면 `DB_URL`의 마지막 경로도 동일하게 맞춥니다.

터미널에서 실행할 경우 해당 터미널에도 환경변수를 설정해야 합니다. `application.yaml`은 환경변수를 참조하며, 실제 접속 정보는 커밋하지 않습니다.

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
