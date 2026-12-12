package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.member.domain.MemberDisplay;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.util.List;

public record StudentStatusDetailResponse(
        String studyName,
        String memberName,
        String handle, // 유저 핸들(아이디)
        List<RoundStatusDto> roundStatuses,
        Integer totalRounds) {

    public static StudentStatusDetailResponse of(Study study, Student student, List<RoundStatusDto> roundStatuses) {
        MemberDisplay member = student.displayMember();
        return new StudentStatusDetailResponse(
                study.getName(), member.name(), member.handle(), roundStatuses, roundStatuses.size());
    }
}
