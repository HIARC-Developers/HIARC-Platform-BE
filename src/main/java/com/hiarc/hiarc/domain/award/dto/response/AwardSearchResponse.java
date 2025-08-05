package com.hiarc.hiarc.domain.award.dto.response;

import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.award.domain.AwardStatus;
import com.hiarc.hiarc.domain.award.domain.AwardType;
import java.time.LocalDate;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AwardSearchResponse {
    private Long id;
    private String organizer;
    private String competitionName;
    private String name;
    private String prize;
    private String awardDetail;
    private LocalDate competitionDate;
    private String adminHandle;
    private AwardStatus awardStatus;
    private AwardType awardType;

    public static AwardSearchResponse fromEntity(Award award) {
        return AwardSearchResponse.builder()
                .id(award.getId())
                .organizer(award.getOrganizer()) // 엔티티 필드명에 맞게
                .competitionName(award.getCompetitionName()) // 엔티티 필드명에 맞게
                .prize(award.getPrize())
                // Award 엔티티와 연관된 Member 엔티티에서 정보 가져오기
                .name(award.getMember().getName())
                .adminHandle(award.getMember().getBojHandle())
                .competitionDate(award.getCompetitionDate())
                // .awardStatus(award.getStatus()) // Award 엔티티에 상태 필드가 있다면 매핑
                // .awardType(award.getType()) // Award 엔티티에 타입 필드가 있다면 매핑
                // .awardDetail(...) // 상세 정보 필드가 있다면 매핑
                .build();
    }
}
