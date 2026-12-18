package kr.bomcafe.menu;

import java.util.List;

/** 화면과 주문 검증에서 공유하는 메뉴 한 개와 변경 차수. */
public record Menu(String menuId, String name, String category, int price, boolean soldOut,
                   int revision, List<String> temperatures, boolean allowShot, boolean allowWhip,
                   boolean defaultWhipped) {}
