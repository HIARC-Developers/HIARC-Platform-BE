package com.hiarc.hiarc.domain.semester.domain;

import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.*;

@Getter
@Embeddable
@NoArgsConstructor
public class SemesterRecruitment {

    @Column(length = 500)
    private String generalDescription;

    @Column(length = 500)
    private String militaryDescription;

    @Column(length = 500)
    private String greetingDescription;

    private DateRange dateRange;

    public static SemesterRecruitment createEmptyRecruitment() {
        return new SemesterRecruitment("", "", "", new DateRange());
    }

    public boolean isRecruitingNow() {
        return dateRange != null && dateRange.isRangeNow();
    }

    public void update(DateRange dateRange) {
        this.dateRange = dateRange != null ? dateRange : new DateRange();
    }

    public void update(String generalDescription, String militaryDescription, String greetingDescription) {
        this.generalDescription = generalDescription == null ? this.generalDescription : generalDescription;
        this.militaryDescription = militaryDescription == null ? this.militaryDescription : militaryDescription;
        this.greetingDescription = greetingDescription == null ? this.greetingDescription : greetingDescription;
    }

    @Builder(access = AccessLevel.PRIVATE)
    private SemesterRecruitment(
            String generalDescription, String militaryDescription, String greetingDescription, DateRange dateRange) {
        this.generalDescription = generalDescription;
        this.militaryDescription = militaryDescription;
        this.greetingDescription = greetingDescription;
        this.dateRange = dateRange;
    }

    public static SemesterRecruitment createEmptySemesterRecruitment() {
        return SemesterRecruitment.builder()
                .generalDescription("")
                .militaryDescription("")
                .greetingDescription("")
                .dateRange(new DateRange())
                .build();
    }

    public static SemesterRecruitment createSemesterRecruitment(SemesterRecruitment prev) {
        return SemesterRecruitment.builder()
                .generalDescription(prev.getGeneralDescription())
                .militaryDescription(prev.getMilitaryDescription())
                .greetingDescription(prev.getGreetingDescription())
                .dateRange(new DateRange())
                .build();
    }

    public static SemesterRecruitment createSemesterRecruitment(
            String generalDescription, String militaryDescription, String greetingDescription, DateRange dateRange) {
        return SemesterRecruitment.builder()
                .generalDescription(generalDescription)
                .militaryDescription(militaryDescription)
                .greetingDescription(greetingDescription)
                .dateRange(dateRange)
                .build();
    }

    public static SemesterRecruitment createSemesterRecruitment(DateRange dateRange) {
        String generalDescription =
                """
                학회 가입 절차가 거의 완료되었습니다!

                학회비 20,000원(한 학기 기준)을 아래 계좌로 입금해 주세요.
                입금 계좌: 123412341234 (카카오뱅크 / 하이악)

                ※ 동명이인 구분을 위해 반드시 아래 형식에 맞춰 입금자명을 작성해 주세요.
                형식 : 이름 + 전화번호 뒷 4자리 (ex. 홍길동5678)

                입금이 확인되면 회원 가입이 자동으로 완료됩니다.
                """;

        String militaryDescription =
                """
                학회 가입 절차가 완료되었습니다!
                (군 휴학 중이신 분들은 학회비가 면제됩니다.)
                """;

        String greetingDescription =
                """
                00/00일 이후, 공지사항 페이지에서
                - HI-ARC 디스코드 커뮤니티 초대 링크
                - 카카오톡 공지 오픈채팅방 링크
                를 게시할 예정이니 꼭 확인해 주세요.

                추가 문의사항이 있다면, 하이아크 공식 카카오채널을 통해 연락 주세요.

                HI-ARC 학회 가입을 환영합니다!
                """;

        return SemesterRecruitment.builder()
                .generalDescription(generalDescription)
                .militaryDescription(militaryDescription)
                .greetingDescription(greetingDescription)
                .dateRange(dateRange)
                .build();
    }
}
