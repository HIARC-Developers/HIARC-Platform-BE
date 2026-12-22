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
    private final StudyRepository studyRepository;

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional(readOnly = true)
    public void downloadStudyMembers(Long studyId, HttpServletResponse response) throws IOException {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));
        List<Integer> allRounds =
                study.getLectures().stream().map(Lecture::getRound).sorted().toList();

        List<StudyMemberDto> studyMemberList = instructorStudyService.findStudyMembersByStudyId(studyId);

        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"study_members_" + studyId + ".csv\"");

        response.getOutputStream().write(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

        try (CSVWriter writer =
                new CSVWriter(new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8))) {
            List<String> headers = new ArrayList<>(List.of("순번", "이름", "핸들명", "학번", "연락처", "이메일", "학과"));
            allRounds.forEach(round -> headers.add(round + "회차 출석"));
            headers.add("출석 통계");
            allRounds.forEach(round -> headers.add(round + "회차 과제"));
            headers.add("과제 통계");
            writer.writeNext(headers.toArray(new String[0]));

            for (int i = 0; i < studyMemberList.size(); i++) {
                StudyMemberDto member = studyMemberList.get(i);

                List<String> rowData = new ArrayList<>(List.of(
                        String.valueOf(i + 1),
                        member.memberName(),
                        member.handle(),
                        member.studentId(),
                        member.phoneAddress(),
                        member.email(),
                        member.department()));

                allRounds.forEach(round -> {
                    boolean attended = member.attendanceStatusByRound().getOrDefault(round, false);
                    rowData.add(attended ? "O" : "X");
                });
                rowData.add(member.attendanceCount() + "/" + allRounds.size());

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
