package com.hiarc.hiarc.global.initialize;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Grade;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.dao.StudyMemberRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Difficulty;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyMember;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("test")
@RequiredArgsConstructor
public class TestDataInitializer implements CommandLineRunner {

    private final MemberRepository memberRepository;
    private final SemesterRepository semesterRepository;
    private final SemesterMemberRepository semesterMemberRepository;
    private final StudyRepository studyRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final AwardRepository awardRepository;
    private final AnnouncementRepository announcementRepository;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        // ---------- 1. Member 3명 ----------
        Member guest = Member.builder()
                .name("게스트A")
                .email("prof@test.com")
                .bojHandle("asdf")
                .grade(Grade.SENIOR)
                .memberRole(MemberRole.GUEST)
                .isSignupCompleted(true)
                .build();

        Member associate = Member.builder()
                .name("준회원B")
                .email("hong@test.com")
                .bojHandle("qwer")
                .grade(Grade.FRESHMAN)
                .memberRole(MemberRole.ASSOCIATE)
                .isSignupCompleted(true)
                .build();

        Member regular = Member.builder()
                .name("정회원C")
                .email("lee@test.com")
                .bojHandle("xcbv")
                .grade(Grade.JUNIOR)
                .memberRole(MemberRole.REGULAR)
                .isSignupCompleted(true)
                .build();

        Member admin = Member.builder()
                .name("관리자D")
                .email("lee@test.com")
                .bojHandle("lqwtas")
                .grade(Grade.JUNIOR)
                .memberRole(MemberRole.ADMIN)
                .isSignupCompleted(true)
                .build();

        memberRepository.saveAll(List.of(guest, associate, regular));

        // ---------- 2. Semester ----------
        Semester semester = Semester.builder()
                .semesterYear(2025)
                .semesterType(SemesterType.FIRST)
                .startDate(LocalDate.of(2025, 3, 1))
                .endDate(LocalDate.of(2025, 6, 30))
                .semesterStatus(ActiveStatus.IN_PROGRESS)
                .recruitment(new SemesterRecruitment(
                        "일반 모집 설명",
                        "군휴학 모집 설명",
                        "환영 인사",
                        new DateRange(LocalDate.of(2025, 2, 1), LocalDate.of(2025, 2, 15))))
                .build();

        semesterRepository.save(semester);

        // ---------- 3. SemesterMember ----------
        semesterMemberRepository.saveAll(List.of(
                SemesterMember.createPendingSemesterMember(semester, guest),
                SemesterMember.createPendingSemesterMember(semester, associate),
                SemesterMember.createPendingSemesterMember(semester, regular),
                SemesterMember.createPendingSemesterMember(semester, admin)));

        // ---------- 4. Study 2개 ----------
        Study algoStudy = Study.builder()
                .name("알고리즘 스터디")
                .instructor(guest)
                .semester(semester)
                .dateRange(new DateRange(LocalDate.of(2025, 3, 5), LocalDate.of(2025, 6, 10)))
                .startTime(LocalTime.of(19, 0))
                .isOnline(true)
                .lang("Java")
                .studyStatus(ActiveStatus.RECRUITING)
                .difficulty(Difficulty.MEDIUM)
                .totalRound(12)
                .introduction("백준 알고리즘 문제 풀이")
                .build();

        Study webStudy = Study.builder()
                .name("웹 개발 스터디")
                .instructor(guest)
                .semester(semester)
                .dateRange(new DateRange(LocalDate.of(2025, 3, 7), LocalDate.of(2025, 6, 15)))
                .startTime(LocalTime.of(18, 0))
                .isOnline(false)
                .lang("Spring Boot")
                .studyStatus(ActiveStatus.IN_PROGRESS)
                .difficulty(Difficulty.EASY)
                .totalRound(10)
                .introduction("Spring Boot로 게시판 만들기")
                .build();

        studyRepository.saveAll(List.of(algoStudy, webStudy));

        // ---------- 5. StudyMember ----------
        studyMemberRepository.saveAll(List.of(
                // 알고리즘 스터디: 강사 + 학생 1
                StudyMember.createStudyMember(associate, algoStudy),
                StudyMember.createStudyMember(associate, webStudy),
                StudyMember.createStudyMember(regular, algoStudy),
                StudyMember.createStudyMember(regular, webStudy)));
        /*

                // --- Award 데이터 생성 ---
                Award officialAward = Award.createOfficialAward(
                        "ACM",
                        "ACM ICPC",
                        "금상",
                        LocalDate.of(2024, 11, 15),
                        associate
                );

                Award personalAward = Award.createPersonalAward(
                        "CodeForces",
                        "Round 123",
                        null,  // 참여만
                        LocalDate.of(2024, 10, 1),
                        regular
                );

                awardRepository.saveAll(List.of(officialAward, personalAward));

                // --- Announcement 데이터 생성 ---
                Announcement commonAnnouncement = Announcement.createCommonAnnouncement(
                        "2025학년도 1학기 수강신청 안내",
                        "2025년 1학기 수강신청 기간 안내입니다.",
                        AnnouncementType.GENERAL,
                        "https://apply.example.com",
                        LocalDate.of(2025, 1, 10),
                        LocalDate.of(2025, 1, 20),
                        true,
                        semester
                );

                Announcement studyAnnouncement = Announcement.createStudyAnnouncement(
                        "알고리즘 스터디 3회차 일정 안내",
                        "3회차 모임은 3월 19일 금요일 오후 7시에 온라인으로 진행됩니다.",
                        true,
                        semester,
                        algoStudy,
                        null // 강의(Lecture)는 null로 처리
                );

                announcementRepository.saveAll(List.of(commonAnnouncement, studyAnnouncement));
        */

    }
}
