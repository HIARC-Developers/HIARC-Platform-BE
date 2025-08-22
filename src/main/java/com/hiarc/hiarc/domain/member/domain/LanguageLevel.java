package com.hiarc.hiarc.domain.member.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum LanguageLevel {
    BEGINNER("전혀 모른다", "기본 문법도 잘 모름"),
    BASIC("조금 안다", "기본 입/출력만 할 줄 안다"),
    INTERMEDIATE("조금 알고있다", "기본 문법만 알고 있다 ex) 조건문 / 반복문"),
    ADVANCED("잘 알고있다", "기초 알고리즘을 다룰 수 있다"),
    EXPERT("매우 잘 알고있다", "복잡한 알고리즘도 능숙하게 구현가능"),
    OTHER("기타", "기타");

    private final String koreanName;
    private final String description;

    // 한국어 이름으로 enum 찾기
    public static LanguageLevel fromKoreanName(String koreanName) {
        for (LanguageLevel level : LanguageLevel.values()) {
            if (level.getKoreanName().equals(koreanName)) {
                return level;
            }
        }
        throw new IllegalArgumentException("해당하는 언어 수준을 찾을 수 없습니다: " + koreanName);
    }

    // 레벨 순서 (0부터 시작)
    public int getOrder() {
        return this.ordinal();
    }

    // 다음 레벨 반환
    public LanguageLevel getNextLevel() {
        LanguageLevel[] levels = LanguageLevel.values();
        int nextIndex = this.ordinal() + 1;
        return nextIndex < levels.length ? levels[nextIndex] : this;
    }

    // 이전 레벨 반환
    public LanguageLevel getPreviousLevel() {
        int prevIndex = this.ordinal() - 1;
        return prevIndex >= 0 ? LanguageLevel.values()[prevIndex] : this;
    }

    // 특정 레벨 이상인지 확인
    public boolean isAtLeast(LanguageLevel other) {
        return this.ordinal() >= other.ordinal();
    }

    // 특정 레벨 미만인지 확인
    public boolean isBelow(LanguageLevel other) {
        return this.ordinal() < other.ordinal();
    }
}
