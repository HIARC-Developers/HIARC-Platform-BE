package com.hiarc.hiarc.domain.recruitment.application;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitingMemberUpdateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitmentCreateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitmentUpdateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.response.AdminRecruitmentDetailResponse;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitingMemberResponse;
import com.hiarc.hiarc.domain.semester.application.SemesterMemberApprovalPublisher;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.opencsv.CSVWriter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminRecruitmentService {

    private final MemberV3Repository memberV3Repository;
    private final SemesterMemberV3Repository semesterMemberV3Repository;
    private final SemesterRepository semesterRepository;
    private final SemesterQueryService semesterQueryService;
    private final RecruitmentValidator recruitmentValidator;
    private final SemesterMemberApprovalPublisher approvalPublisher;

    @Transactional
    public void createRecruitment(Long semesterId, RecruitmentCreateRequest request) {
        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        if (semester.isRecruitingNow()) {
            throw new GeneralException(ErrorStatus.RECRUITMENT_ALREADY_IN_PROGRESS);
        }

        if (semesterQueryService.getCurrentRecruitingSemester().isPresent()) {
            throw new GeneralException(ErrorStatus.RECRUITMENT_SEMESTER_EXISTS);
        }

        recruitmentValidator.validateRecruitmentTime(request.startDate(), request.endDate());

        SemesterRecruitment recruitment =
                SemesterRecruitment.createSemesterRecruitment(new DateRange(request.startDate(), request.endDate()));

        semester.updateRecruitment(recruitment);
    }

    @Transactional(readOnly = true)
    public AdminRecruitmentDetailResponse getRecruitmentDetail(Long semesterId) {
        if (semesterId == null) {
            semesterId = semesterQueryService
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

        // 지금 리크루팅 중인 "다른" 학기가 존재할 경우 에러
        if (semesterQueryService.getCurrentRecruitingSemester().isPresent()
                && !semesterQueryService.getCurrentRecruitingSemester().get().equals(semester)) {
            throw new GeneralException(ErrorStatus.RECRUITMENT_SEMESTER_EXISTS);
        }

        if (request.startDate() != null && request.endDate() != null) {
            recruitmentValidator.validateRecruitmentTime(request.startDate(), request.endDate());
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

        return semesterMemberV3Repository
                .findBySemesterOrderById(semester, pageable)
                .map(RecruitingMemberResponse::from);
    }

    @Transactional
    public void updateRecruitingMember(Long semesterId, Long memberId, RecruitingMemberUpdateRequest request) {
        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        MemberV3 member = memberV3Repository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        SemesterMemberV3 semesterMember = semesterMemberV3Repository
                .findBySemesterAndMember(semester, member)
                .orElseThrow(() -> new GeneralException(ErrorStatus.RECRUITMENT_APPLICANT_NOT_FOUND));

        if (semesterMember.getAdminRole() != AdminRole.NONE) { // 관리자에 대한 모집 상태 변경일 경우
            throw new GeneralException(ErrorStatus.ADMIN_STATUS_CHANGE_ERROR);
        }

        if (semesterMember.getApplicationStatus() == request.applicationStatus()) { // 동일한 상태 변경일 경우
            throw new GeneralException(ErrorStatus.DUPLICATED_STATUS_CHANGE);
        }

        Semester currentRecruitingSemester =
                semesterQueryService.getCurrentRecruitingSemester().orElse(null);

        // 요청 학기가 모집중인 학기일 경우
        if (semester.equals(currentRecruitingSemester)) {
            if (semester.getEndDate().isBefore(LocalDate.now())) { // 요청 학기가 과거 학기일 경우
                throw new GeneralException(ErrorStatus.PREVIOUS_RECRUITMENT_ERROR);
            } else if (semester.getStartDate().isAfter(LocalDate.now())) { // 요청 학기가 미래 학기일 경우
                semesterMember.updateApplicationStatusOnly(request.applicationStatus());
            } else { // 요청 학기가 현재 학기일 경우
                semesterMember.updateApplicationStatus(request.applicationStatus());
                semesterMemberV3Repository.save(semesterMember); // registerEvent 발행은 명시적 save 시점에만 일어난다
            }
        } else { // 요청 학기가 모집중인 학기가 아닌 경우 || 모집중인 학기가 없는 경우
            if (semester.getEndDate().isBefore(LocalDate.now())) { // 요청 학기가 과거 학기일 경우
                semesterMember.updateApplicationStatusOnly(request.applicationStatus());
            } else if (semester.getStartDate().isAfter(LocalDate.now())) { // 요청 학기가 미래 학기일 경우
                semesterMember.updateApplicationStatusOnly(request.applicationStatus());
            } else { // 요청 학기가 현재 학기일 경우
                semesterMember.updateApplicationStatus(request.applicationStatus());
                semesterMemberV3Repository.save(semesterMember); // registerEvent 발행은 명시적 save 시점에만 일어난다
            }
        }

        // 승인 이벤트는 학기와 무관하게 발행한다. 위 5개 분기(현재 학기 발행 경로 2개 + 미래·과거 미발행 경로 3개)가
        // 모두 여기로 모이므로 한 번만 호출한다 — 과거 학기 PREVIOUS_RECRUITMENT_ERROR 는 이미 예외로 빠져나간 뒤다.
        approvalPublisher.publishIfApproved(semesterMember);
    }

    @Transactional(readOnly = true)
    public void downloadApplicantsList(Long semesterId, HttpServletResponse response) throws IOException {
        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        List<SemesterMemberV3> applicants = semesterMemberV3Repository.findBySemesterOrderById(semester);

        // 1. HTTP 헤더 설정 (UTF-8 BOM 추가)
        response.setContentType("text/csv; charset=UTF-8");
        String fileName = "hiarc_applicants_" + semester.getName() + ".csv";
        response.setHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"");

        response.getOutputStream().write(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

        try (CSVWriter writer =
                new CSVWriter(new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8))) {
            // 2. CSV 헤더 (컬럼명)
            List<String> headers = new ArrayList<>(List.of(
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
                    "기대하는 활동"));
            writer.writeNext(headers.toArray(new String[0]));

            // 3. 각 지원자의 정보를 CSV 행으로 추가
            for (SemesterMemberV3 semesterMember : applicants) {
                MemberV3 member = semesterMember.getMember();

                String languages = member.getLanguages() != null ? member.getLanguages() : "";
                String languageLevel = member.getLanguageLevel() != null ? member.getLanguageLevel() : "";
                String motivations = member.getMotivations() != null ? member.getMotivations() : "";
                String expectedActivity = member.getExpectedActivity() != null ? member.getExpectedActivity() : "";

                List<String> rowData = new ArrayList<>(List.of(
                        String.valueOf(semesterMember.getId()),
                        member.getName(),
                        member.getStudentId(),
                        member.getPhoneAddress(),
                        member.getEmail(),
                        semesterMember.getApplicationStatus().getDisplayName(),
                        member.getDepartment(),
                        member.getIsDoubleMajor() == null ? "" : (member.getIsDoubleMajor() ? "예" : "아니오"),
                        member.getGrade() != null ? member.getGrade().getDisplayName() : "",
                        member.getAbsenceStatus() != null
                                ? member.getAbsenceStatus().getDisplayName()
                                : "",
                        member.getHandle(),
                        languages,
                        languageLevel,
                        motivations,
                        expectedActivity));

                writer.writeNext(rowData.toArray(new String[0]));
            }
        }
    }
}
