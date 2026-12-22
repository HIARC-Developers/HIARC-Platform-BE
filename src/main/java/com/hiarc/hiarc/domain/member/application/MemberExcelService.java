package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.dto.MemberExcelDto;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.opencsv.CSVWriter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberExcelService {

    private final SemesterMemberV3Repository semesterMemberV3Repository;
    private final StudentRepository studentRepository;
    private final SemesterRepository semesterRepository;
    private final SemesterQueryService semesterQueryService;

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public void downloadMembersBySemester(Long semesterId, HttpServletResponse response) throws IOException {
        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));
        List<MemberExcelDto> memberList = findMembersForExcelBySemester(semester);

        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"hiarc_members_" + semesterId + ".csv\"");

        // BOM 추가 (Excel에서 한글 깨짐 방지)
        response.getOutputStream().write(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

        try (CSVWriter writer =
                new CSVWriter(new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8))) {
            writer.writeNext(new String[] {
                "순번",
                "이름",
                "핸들명",
                "학번",
                "연락처",
                "이메일",
                "학과",
                "복수전공 여부",
                "학년",
                "재학 상태",
                "해당 학기 참여 스터디",
                "이전 참여 학기",
                "현재 상태"
            });

            for (int i = 0; i < memberList.size(); i++) {
                MemberExcelDto member = memberList.get(i);
                String[] rowData = {
                    String.valueOf(i + 1),
                    member.name(),
                    member.handle(),
                    member.studentId(),
                    member.phoneAddress(),
                    member.email(),
                    member.department(),
                    member.isDoubleMajor(),
                    member.grade(),
                    member.absenceStatus(),
                    member.studiesInSemester(),
                    member.previousSemesters(),
                    member.currentStatus()
                };
                writer.writeNext(rowData);
            }
        }
    }

    private List<MemberExcelDto> findMembersForExcelBySemester(Semester semester) {
        List<SemesterMemberV3> semesterMembers = semesterMemberV3Repository.findBySemesterOrderById(semester);

        return semesterMembers.stream()
                .map(semesterMember -> {
                    MemberV3 member = semesterMember.getMember();

                    String studiesInSemester = studentRepository.findByMemberAndStudySemester(member, semester).stream()
                            .map(student -> student.getStudy().getName())
                            .collect(Collectors.joining(", "));

                    String previousSemesters = semesterMemberV3Repository.findByMember(member).stream()
                            .filter(sm -> !sm.getSemester().equals(semester)) // 현재 학기는 제외
                            .map(sm -> sm.getSemester().getName()) // "2025년 1학기" 같은 형태
                            .collect(Collectors.joining(", "));

                    String currentStatus;
                    Semester currentSemester = semesterQueryService
                            .getCurrentSemester()
                            .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));
                    if (semester == currentSemester) {
                        currentStatus = (member.getMemberRole() == MemberRole.REGULAR
                                        || member.getMemberRole() == MemberRole.ADMIN)
                                ? "학회원"
                                : "탈퇴";
                    } else {
                        currentStatus = (member.getMemberRole() == MemberRole.REGULAR
                                        || member.getMemberRole() == MemberRole.ADMIN)
                                ? "학회원"
                                : "휴면";
                    }

                    // 가입 전(GUEST)인 운영진·강사도 학기 명단에 있을 수 있어 신상 항목은 null 가능
                    String isDoubleMajor =
                            member.getIsDoubleMajor() == null ? "" : (member.getIsDoubleMajor() ? "O" : "X");

                    return new MemberExcelDto(
                            member.getName(),
                            member.getHandle(),
                            member.getStudentId(),
                            member.getPhoneAddress(),
                            member.getEmail(),
                            member.getDepartment(),
                            isDoubleMajor,
                            member.getGrade() != null ? member.getGrade().getDisplayName() : "",
                            member.getAbsenceStatus() != null
                                    ? member.getAbsenceStatus().getDisplayName()
                                    : "",
                            studiesInSemester,
                            previousSemesters,
                            currentStatus);
                })
                .toList();
    }
}
