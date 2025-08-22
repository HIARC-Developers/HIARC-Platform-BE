package com.hiarc.hiarc.domain.recruitment.application;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.LanguageLevel;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.domain.Motivation;
import com.hiarc.hiarc.domain.member.domain.ProgrammingLanguage;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitingMemberUpdateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitmentUpdateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.response.AdminRecruitmentDetailResponse;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitingMemberResponse;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.RecruitmentUtil;
import com.hiarc.hiarc.global.util.SemesterUtil;
import com.opencsv.CSVWriter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminRecruitmentService {

    private final MemberRepository memberRepository;
    private final SemesterMemberRepository semesterMemberRepository;
    private final SemesterRepository semesterRepository;
    private final SemesterUtil semesterUtil;
    private final RecruitmentUtil recruitmentUtil;

    @Transactional
    public void createRecruitment(Long semesterId) {
        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        if (semesterUtil.getCurrentRecruitingSemester().isPresent()) {
            throw new GeneralException(ErrorStatus.RECRUITMENT_SEMESTER_EXISTS);
        }

        if (semester.isRecruitingNow()) {
            throw new GeneralException(ErrorStatus.RECRUITMENT_ALREADY_IN_PROGRESS);
        }

        SemesterRecruitment previousRecruitment = semesterUtil
                .findPreviousSemester(semester)
                .map(Semester::getRecruitment)
                .orElseGet(SemesterRecruitment::createEmptySemesterRecruitment);

        SemesterRecruitment recruitment = SemesterRecruitment.createSemesterRecruitment(previousRecruitment);

        semester.updateRecruitment(recruitment);
    }

    @Transactional(readOnly = true)
    public AdminRecruitmentDetailResponse getRecruitmentDetail(Long semesterId) {
        if (semesterId == null) {
            semesterId = semesterUtil
                    .getCurrentSemester()
                    .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND))
                    .getId();
        }

        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        return AdminRecruitmentDetailResponse.from(semester);
    }

    @Transactional
    public void updateRecruitment(Long semesterId, RecruitmentUpdateRequest request) {
        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        if (semester.getRecruitment() == null) {
            throw new GeneralException(ErrorStatus.RECRUITMENT_SEMESTER_NOT_IN_PROGRESS);
        }

        if (request.startDate() != null && request.endDate() != null) {
            recruitmentUtil.validateRecruitmentTime(request.startDate(), request.endDate());
            semester.getRecruitment().update(new DateRange(request.startDate(), request.endDate()));
        }

        semester.getRecruitment()
                .update(request.generalDescription(), request.militaryDescription(), request.greetingDescription());
    }

    @Transactional(readOnly = true)
    public Page<RecruitingMemberResponse> getRecruitingMembers(Long semesterId, Pageable pageable) {
        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        return semesterMemberRepository
                .findBySemesterOrderById(semester, pageable)
                .map(RecruitingMemberResponse::from);
    }

    @Transactional
    public void updateRecruitingMember(Long semesterId, Long memberId, RecruitingMemberUpdateRequest request) {
        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        SemesterMember semesterMember = semesterMemberRepository
                .findBySemesterAndMember(semester, member)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RECRUITMENT_APPLICANT_NOT_FOUND));

        if (semesterMember.getAdminRole() != AdminRole.NONE) { // 관리자에 대한 모집 상태 변경일 경우
            throw new GeneralException(ErrorStatus.ADMIN_STATUS_CHANGE_ERROR);
        }

        if (semesterMember.getApplicationStatus() == request.applicationStatus()) { // 동일한 상태 변경일 경우
            throw new GeneralException(ErrorStatus.DUPLICATED_STATUS_CHANGE);
        }

        Semester currentRecruitingSemester =
                semesterUtil.getCurrentRecruitingSemester().orElse(null);

        // 요청 학기가 모집중인 학기일 경우
        if (semester.equals(currentRecruitingSemester)) {
            if (semester.getEndDate().isBefore(LocalDate.now())) { // 요청 학기가 과거 학기일 경우
                throw new GeneralException(ErrorStatus.PREVIOUS_RECRUITMENT_ERROR);
            } else if (semester.getStartDate().isAfter(LocalDate.now())) { // 요청 학기가 미래 학기일 경우
                semesterMember.updateApplicationStatusOnly(request.applicationStatus());
            } else { // 요청 학기가 현재 학기일 경우
                semesterMember.updateApplicationStatusWithMemberRole(request.applicationStatus());
            }
        } else { // 요청 학기가 모집중인 학기가 아닌 경우 || 모집중인 학기가 없는 경우
            if (semester.getEndDate().isBefore(LocalDate.now())) { // 요청 학기가 과거 학기일 경우
                semesterMember.updateApplicationStatusOnly(request.applicationStatus());
            } else if (semester.getStartDate().isAfter(LocalDate.now())) { // 요청 학기가 미래 학기일 경우
                semesterMember.updateApplicationStatusOnly(request.applicationStatus());
            } else { // 요청 학기가 현재 학기일 경우
                semesterMember.updateApplicationStatusWithMemberRole(request.applicationStatus());
            }
        }
    }

    @Transactional(readOnly = true)
    public void downloadApplicantsList(Long semesterId, HttpServletResponse response) throws IOException {
        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        List<SemesterMember> applicants = semesterMemberRepository.findBySemesterAndApplicationStatusOrderById(
                semester, ApplicationStatus.PENDING_APPROVAL);

        // 1. HTTP 헤더 설정 (UTF-8 BOM 추가)
        response.setContentType("text/csv;charset=UTF-8");
        String fileName = "hiarc_applicants_" + semester.getName() + ".csv";
        response.setHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
        response.getOutputStream().write(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

        try (CSVWriter writer =
                new CSVWriter(new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8))) {
            // 2. CSV 헤더 (컬럼명) 수정
            writer.writeNext(new String[] {
                "신청 ID",
                "이름",
                "학번",
                "연락처",
                "이메일",
                "신청 상태",
                "학과",
                "복수전공 여부",
                "학년",
                "재학 상태",
                "백준 핸들",
                "사용 가능 언어",
                "언어 숙련도",
                "지원 동기",
                "기대하는 활동"
            });

            // 3. 각 지원자의 정보를 CSV 행으로 추가
            for (SemesterMember semesterMember : applicants) {
                Member member = semesterMember.getMember();

                // 비트마스크/인덱스를 문자열로 변환
                String languages = convertMaskToLanguagesString(member.getLanguagesMask());
                String motivations = convertMaskToMotivationsString(member.getMotivationsMask());
                String languageLevel = member.getLanguageLevel() != null
                        ? member.getLanguageLevel().getKoreanName()
                        : "";

                String[] rowData = {
                    String.valueOf(semesterMember.getId()),
                    member.getName(),
                    member.getStudentId(),
                    member.getPhoneAddress(),
                    member.getEmail(),
                    semesterMember.getApplicationStatus().toString(),
                    // --- 새로 추가된 정보 ---
                    member.getDepartment(),
                    String.valueOf(member.getIsDoubleMajor()),
                    member.getGrade().toString(), // Enum에 getDescription()이 있다고 가정
                    member.getAbsenceStatus().toString(), // Enum에 getDescription()이 있다고 가정
                    member.getBojHandle(),
                    languages,
                    languageLevel,
                    motivations,
                    member.getExpectedActivity()
                };
                writer.writeNext(rowData); // 빠져있던 writeNext() 호출 추가
            }
        }
    }

    // 헬퍼 메서드: 비트마스크/인덱스 변환 로직 (서비스 클래스 내 private 메서드로 추가)
    private String convertMaskToLanguagesString(Integer mask) {
        if (mask == null) return "";
        List<ProgrammingLanguage> languages = new ArrayList<>();
        ProgrammingLanguage[] allLanguages = ProgrammingLanguage.values();
        for (int i = 0; i < allLanguages.length; i++) {
            if ((mask & (1 << i)) != 0) {
                languages.add(allLanguages[i]);
            }
        }
        return languages.stream()
                .map(Enum::name) // 또는 .map(ProgrammingLanguage::getDescription)
                .collect(Collectors.joining(", "));
    }

    private String convertMaskToMotivationsString(Integer mask) {
        if (mask == null) return "";
        List<Motivation> motivations = new ArrayList<>();
        Motivation[] allMotivations = Motivation.values();
        for (int i = 0; i < allMotivations.length; i++) {
            if ((mask & (1 << i)) != 0) {
                motivations.add(allMotivations[i]);
            }
        }
        return motivations.stream().map(Enum::name).collect(Collectors.joining(", "));
    }

    private String convertIndexToLanguageLevelString(Integer index) {
        if (index == null) return "";
        LanguageLevel[] allLevels = LanguageLevel.values();
        if (index >= 0 && index < allLevels.length) {
            return allLevels[index].name(); // 또는 .getDescription()
        }
        return "N/A";
    }
}
