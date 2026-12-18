![봄카페 · 매장 관리와 키오스크 주문](course/BomCafeProject/docs/screens/cover.png)

<div align="center">

**[프로젝트 폴더](course/BomCafeProject/)　 ·　 [실행 방법](#실행-방법)　 ·　 [시연 순서](course/BomCafeProject/docs/walkthrough.md)　 ·　 [설계도](#설계와-구현)　 ·　 [API](course/BomCafeProject/docs/api.md)　 ·　 [테스트 20건](course/BomCafeProject/docs/tests.md)　 ·　 [커밋 기록](https://github.com/minju49/Yareureong-Yareureong-Yareureong/commits/course/bomcafe-admin/)**

</div>

## 장바구니에 담은 뒤 가격이 바뀐다면?

손님이 **1,800원**짜리 아메리카노를 담고 있는 사이 관리자가 가격을 **2,100원**으로 바꿉니다. 키오스크는 바뀐 금액을 다시 보여 주고 손님의 확인을 기다립니다. 이미 접수한 주문에는 주문 당시의 단가가 남습니다.

| 손님이 주문한 세 잔 | 관리자가 조회한 같은 주문 |
|:--|:--|
| [![손님 장바구니](course/BomCafeProject/docs/screens/kiosk.png)](course/BomCafeProject/docs/screens/kiosk.png) | [![주문 내역 상세](course/BomCafeProject/docs/screens/detail.png)](course/BomCafeProject/docs/screens/detail.png) |
| 샷을 추가한 아메리카노 두 잔과 따뜻한 카페라떼 한 잔 | 아메리카노 가격을 바꾼 뒤에도 첫 주문은 **7,500원** |

<details>
<summary><b>품절로 바꿨을 때 양쪽 화면 보기</b></summary>

| 매장 관리 · 품절 처리 | 손님 화면 · 장바구니 재확인 |
| --- | --- |
| ![관리자 메뉴판](course/BomCafeProject/docs/screens/manage-sold.png) | ![품절 안내](course/BomCafeProject/docs/screens/sold.png) |

손님이 열어 둔 메뉴판도 주기적으로 새로 읽습니다. 화면이 갱신되기 전에 주문을 눌러도 서버가 저장 직전 판매 상태를 다시 확인합니다.

</details>

## 실행 방법

**제출용 Windows ZIP**　압축을 전부 풀고 `1_실행.cmd`를 엽니다. 전용 MariaDB와 Spring Boot가 시작되면 손님 화면이 열립니다. 종료하려면 실행 창에서 Enter를 누릅니다. `2_JUnit_테스트.cmd`는 별도의 임시 MariaDB에서 실행됩니다.

**GitHub에서 미리보기**　JDK 21 이상과 Git을 준비합니다. 처음 실행할 때 Maven과 의존성을 받습니다.

```powershell
git clone --single-branch --branch course/bomcafe-admin https://github.com/minju49/Yareureong-Yareureong-Yareureong.git
cd Yareureong-Yareureong-Yareureong/course/BomCafeProject
.\mvnw.cmd spring-boot:test-run
```

손님 화면은 [127.0.0.1:18785](http://127.0.0.1:18785/), 매장 관리는 [admin.html](http://127.0.0.1:18785/admin.html)입니다. 로컬 실습 계정은 `admin` / `Bom2026!`입니다. macOS와 Linux에서는 `./mvnw spring-boot:test-run`을 사용합니다. 미리보기는 H2를 사용해 종료하면 초기 상태로 돌아갑니다.

<details>
<summary><b>소스에서 MariaDB로 실행하기</b></summary>

전용 데이터베이스 `bom_course`를 UTF-8(utf8mb4)로 만들고 해당 DB에만 SELECT, INSERT, UPDATE, CREATE, REFERENCES, INDEX 권한이 있는 계정을 준비합니다. 실습 데이터는 처음 연결할 때 채워집니다.

```powershell
$env:BOM_DB_URL = 'jdbc:mariadb://127.0.0.1:3306/bom_course'
$env:BOM_DB_USER = Read-Host '전용 DB 아이디'
$env:BOM_DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'DB 암호' -AsSecureString)).Password
.\mvnw.cmd clean package
java -jar target/bomcafe.jar
```

사용할 포트를 바꾸려면 `BOM_PORT`를 설정합니다. 전용 관리자 암호는 첫 실행 전에 `BOM_ADMIN_PASSWORD`로 지정할 수 있습니다. 이 저장소에는 개인 PC의 DB와 실행용 바이너리를 올리지 않습니다.

</details>

## 설계와 구현

[StarUML 통합본 다운로드](https://github.com/minju49/Yareureong-Yareureong-Yareureong/raw/refs/heads/course/bomcafe-admin/course/BomCafe.mdj)　·　[분석·설계 ZIP 다운로드](https://github.com/minju49/Yareureong-Yareureong-Yareureong/raw/refs/heads/course/bomcafe-admin/course/봄카페_UML파일.zip)　·　[비기능 검증 6항목](course/BomCafeProject/docs/diagrams/D14.png)

![손님 및 관리자 화면, Spring Boot, MariaDB 구성](course/BomCafeProject/docs/diagrams/architecture.png)

| 기능 | 설계 | 소스 | 확인한 동작 |
|---|---|---|---|
| 관리자 로그인 | [D05](course/BomCafeProject/docs/diagrams/D05.png) | [AuthService](course/BomCafeProject/src/main/java/kr/bomcafe/admin/AuthService.java) | 로그인한 브라우저에만 관리 권한 부여 |
| 가격·품절 변경 | [D06](course/BomCafeProject/docs/diagrams/D06.png) | [MenuService](course/BomCafeProject/src/main/java/kr/bomcafe/menu/MenuService.java) | 다른 창에서 먼저 바꾼 정보를 보존 |
| 주문 저장 | [D07](course/BomCafeProject/docs/diagrams/D07.png) | [OrderService](course/BomCafeProject/src/main/java/kr/bomcafe/order/OrderService.java) | 같은 요청을 동시에 보내도 주문 한 건만 접수 |
| 주문 조회 | [D08](course/BomCafeProject/docs/diagrams/D08.png) | [OrderController](course/BomCafeProject/src/main/java/kr/bomcafe/order/OrderController.java) | 확정 시점의 단가와 옵션으로 주문서 표시 |
| 로그아웃 | [D09](course/BomCafeProject/docs/diagrams/D09.png) | [AdminGuard](course/BomCafeProject/src/main/java/kr/bomcafe/web/AdminGuard.java) | 만료된 세션의 수정 요청 거절 |

[유스케이스](course/BomCafeProject/docs/diagrams/A01.png)　·　[클래스 구성](course/BomCafeProject/docs/diagrams/D04.png)　·　[StarUML 원본](course/BomCafeProject/docs/uml/)　·　[ERD](course/BomCafeProject/docs/diagrams/ERD.png)　·　[스키마](course/BomCafeProject/src/main/resources/db/schema.sql)　·　[메뉴 61개](course/BomCafeProject/src/main/resources/db/data.sql)

## 테스트

같은 [JUnit 테스트 20개](course/BomCafeProject/src/test/java/kr/bomcafe/BomCafeTest.java)를 두 환경에서 실행했습니다. 테스트는 서버에 실제 HTTP 요청을 보내며 관리자와 손님의 쿠키를 따로 유지합니다.

| 환경 | 실행 | 통과 | 실패 |
| --- | --- | ---: | ---: |
| Maven · H2 | `.\mvnw.cmd test` | 20 | 0 |
| 제출용 ZIP · MariaDB | `2_JUnit_테스트.cmd` | 20 | 0 |

[시나리오별 기대 결과](course/BomCafeProject/docs/tests.md)　·　[MariaDB 실행 기록](course/BomCafeProject/docs/junit-mariadb.txt)

---

**나야르렁야르렁야르렁대**　/　소프트웨어공학 기말 팀 프로젝트

이 브랜치에서는 로그인부터 메뉴 변경, 손님 주문, 주문 내역 조회까지 한 PC에서 재현할 수 있습니다. 카드 결제와 외부 AI 서버 연결은 실습 범위에서 제외했습니다. [음성 주문 캡스톤 원본은 main에서 보기](https://github.com/minju49/Yareureong-Yareureong-Yareureong/tree/main)
