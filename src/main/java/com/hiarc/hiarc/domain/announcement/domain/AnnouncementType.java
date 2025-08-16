package com.hiarc.hiarc.domain.announcement.domain;

import lombok.Getter;

@Getter
public enum AnnouncementType {
    STUDY("스터디"),
    LECTURE("강의"),
    GENERAL("일반"),
    RATING("하이팅"),
    EXTERNAL("대외"),
    ETC("기타");

    private final String koreanName;

    AnnouncementType(String koreanName) {
        this.koreanName = koreanName;
    }
}
