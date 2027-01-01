package org.example.dongnea.domain.store.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;

// 리뷰에서 고를 수 있는 키워드. DB에는 label이 저장되므로 label을 바꾸면 기존 리뷰와 따로 집계됨
@Getter
@RequiredArgsConstructor
public enum ReviewKeyword {

    // 음식/가격
    GOOD_VALUE("가성비가 좋아요"),
    HEALTHY("건강한 맛이에요"),
    VARIOUS_MENU("메뉴가 다양해요"),
    SPECIAL_MENU("특별한 메뉴가 있어요"),
    SOLO_MENU("1인 메뉴가 있어요"),
    TASTY_DRINK("음료가 맛있어요"),
    FRESH_INGREDIENT("재료가 신선해요"),
    WORTH_PRICE("비싼 만큼 가치 있어요"),
    LARGE_PORTION("양이 많아요"),
    TASTY_DESSERT("디저트가 맛있어요"),
    TASTY_FOOD("음식이 맛있어요"),

    // 장소/분위기
    COMFORTABLE_SEAT("좌석이 편해요"),
    GOOD_FOR_FOCUS("집중하기 좋아요"),
    GOOD_MUSIC("음악이 좋아요"),
    CALM("차분한 분위기예요"),
    GOOD_VIEW("뷰가 좋아요"),
    SPECIAL_DAY("특별한 날 가기 좋아요"),
    UNIQUE_CONCEPT("컨셉이 독특해요"),
    LONG_STAY("오래 머무르기 좋아요"),
    SOLO_SEAT("1인 좌석이 많아요"),
    COZY("아늑해요"),
    CLEAN("청결해요");

    private final String label;

    public static boolean contains(String label) {
        return Arrays.stream(values()).anyMatch(keyword -> keyword.label.equals(label));
    }
}
