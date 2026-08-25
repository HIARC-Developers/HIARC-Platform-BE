package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.StudyMemberDto;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.opencsv.CSVWriter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudyExcelService {

    private final InstructorStudyService instructorStudyService;
    // Study의 전체 회차 목록을 가져오기 위해 StudyRepository 주입
    private final StudyRepository studyRepository;

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional(readOnly = true)
    public void downloadStudyMembers(Long studyId, HttpServletResponse response) throws IOException {

        // 1. 스터디의 모든 lecture 회차를 순서대로 가져옵니다. (예: [1, 3, 5])
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));
        List<Integer> allRounds =
                study.getLectures().stream().map(Lecture::getRound).sorted().toList();

        // 2. DTO 목록을 가져옵니다. (이 DTO는 Map을 사용하도록 수정되었다고 가정)
        List<StudyMemberDto> studyMemberList = instructorStudyService.findStudyMembersByStudyId(studyId);

        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"study_members_" + studyId + ".csv\"");

        response.getOutputStream().write(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

        try (CSVWriter writer =
                new CSVWriter(new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8))) {

            // 3. 헤더를 동적으로 생성합니다.
            List<String> headers = new ArrayList<>(List.of("순번", "이름", "핸들명", "학번", "연락처", "이메일", "학과"));
            allRounds.forEach(round -> headers.add(round + "회차 출석"));
            headers.add("출석 통계");
            allRounds.forEach(round -> headers.add(round + "회차 과제"));
            headers.add("과제 통계");
            writer.writeNext(headers.toArray(new String[0]));

            // 4. 각 멤버에 대해 회차별 데이터를 채웁니다.
            for (int i = 0; i < studyMemberList.size(); i++) {
                StudyMemberDto member = studyMemberList.get(i);

                // ▼▼▼ [수정] 개인정보 필드 추가 ▼▼▼
                List<String> rowData = new ArrayList<>(List.of(
                        String.valueOf(i + 1),
                        member.memberName(),
                        member.linearSolveHandle(),
                        member.studentId(),
                        member.phoneAddress(),
                        member.email(),
                        member.department()));
                // ▲▲▲ [수정] 개인정보 필드 추가 ▲▲▲

                // 회차별 출석 상태 (Map에서 조회)
                allRounds.forEach(round -> {
                    boolean attended = member.attendanceStatusByRound().getOrDefault(round, false);
                    rowData.add(attended ? "O" : "X");
                });
                rowData.add(member.attendanceCount() + "/" + allRounds.size());

                // 회차별 과제 상태 (Map에서 조회)
                allRounds.forEach(round -> {
                    boolean completed = member.assignmentStatusByRound().getOrDefault(round, false);
                    rowData.add(completed ? "O" : "X");
                });
                rowData.add(member.assignmentCount() + "/" + allRounds.size());

                writer.writeNext(rowData.toArray(new String[0]));
            }
        }
    }
}
