# 요청과 응답

브라우저가 같은 출처로 JSON을 보냅니다. POST와 PUT은 `X-Bom-Request: kiosk` 헤더를 포함해야 합니다. 관리 기능은 로그인 때 발급한 `BOMADMIN` 세션도 확인합니다.

| 권한 | 메서드와 경로 | 결과 |
|---|---|---|
| 공개 | GET /api/menu-options | 메뉴, 온도, 가격과 품절 상태, 옵션 요금 |
| 공개 | POST /api/login | 관리자 확인 후 세션 발급 |
| 관리자 | GET /api/admin/session | 현재 로그인한 아이디 |
| 관리자 | PUT /api/admin/menus/{id} | 변경한 메뉴와 새 revision |
| 공개 | POST /api/orders/quote | 저장하지 않고 견적 계산 |
| 공개 | POST /api/orders | 최초 201, 같은 내용의 재전송은 200 |
| 관리자 | GET /api/admin/orders | 주문번호 내림차순 최대 100건 |
| 관리자 | GET /api/admin/orders/{id} | 접수 당시 품목, 수량, 옵션과 합계 |
| 관리자 | POST /api/admin/logout | 세션 만료 |

## 메뉴 수정

`PUT /api/admin/menus/americano`

```json
{"price":2100, "soldOut":false, "revision":0}
```

수정 화면을 열 때 읽은 revision을 보냅니다. 이미 다른 요청이 0에서 1로 변경했다면 409가 돌아옵니다.

## 주문 확정

`POST /api/orders`에 보내는 예시입니다. 아메리카노가 판매 중이고 기본 가격이 1,800원일 때의 요청입니다. 새 주문마다 새로운 UUID가 필요합니다.

```json
{
  "requestId":"3e218e58-74cc-4b32-a776-834d3483ab91",
  "serviceType":"takeaway",
  "expectedTotal":4600,
  "items":[
    {"menuId":"americano", "quantity":2, "temperature":"ice", "shots":1,
     "whip":"normal", "expectedPrice":1800}
  ]
}
```

기본 가격 1,800원에 잔당 샷 500원을 더해 두 잔의 금액을 계산합니다. 이전 요청과 번호만 같고 내용이 다르거나 거래 조건이 달라졌다면 409를 반환합니다. 품목과 주문은 같은 트랜잭션으로 기록합니다.

| 상태 | 처리 |
| --- | --- |
| 400 | 수량·가격·옵션 등 입력값 확인 |
| 401 | 관리자 로그인 필요 또는 인증 실패 |
| 403 | 화면 요청 확인용 헤더 누락 |
| 404 | 메뉴 또는 주문번호 없음 |
| 409 | 변경된 메뉴나 요청 번호 충돌 확인 |
