package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Lecture;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 공개용 커리큘럼 목록 조회를 위한 간단한 응답 DTO.
 * 로그인하지 않은 사용자에게도 노출될 수 있는 최소한의 정보만 포함합니다.
 */
@Schema(description = "공개용 커리큘럼 간단 정보 응답 DTO")
public record CurriculumSimpleResponse(
        @Schema(description = "강의 ID", example = "101") Long lectureId,
        @Schema(description = "강의 회차", example = "1") int round,
        @Schema(description = "강의 제목", example = "1주차: 알고리즘 기초") String title) {

    /**
     * Lecture 엔티티를 CurriculumSimpleResponse DTO로 변환하는 정적 팩토리 메소드.
     *
     * @param lecture 변환할 Lecture 엔티티 객체
     * @return 변환된 DTO 객체
     */
    public static CurriculumSimpleResponse from(Lecture lecture) {
        return new CurriculumSimpleResponse(lecture.getId(), lecture.getRound(), lecture.getTitle());
    }
}
