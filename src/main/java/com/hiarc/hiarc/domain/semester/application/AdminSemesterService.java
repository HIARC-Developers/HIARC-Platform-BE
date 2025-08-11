package com.hiarc.hiarc.domain.semester.application;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.dto.request.SemesterCreateRequest;
import com.hiarc.hiarc.domain.semester.dto.request.SemesterUpdateRequest;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterCreateResponse;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterSimpleResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.SemesterUtil;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminSemesterService {

    private final SemesterRepository semesterRepository;
    private final SemesterMemberRepository semesterMemberRepository;
    private final SemesterUtil semesterUtil;

    @Transactional
    public SemesterCreateResponse createSemester(SemesterCreateRequest request) {
        if (semesterRepository
                .findBySemesterYearAndSemesterType(request.semesterYear(), request.semesterType())
                .isPresent()) {
            throw new GeneralException(ErrorStatus.SEMESTER_ALREADY_EXISTS);
        }

        // 새 학기 생성
        Semester semester =
                semesterRepository.save(Semester.createSemester(request.semesterYear(), request.semesterType()));

        // 이전 학기 찾기
        Optional<Semester> previousSemester = semesterUtil.findPreviousSemester(semester);

        // 이전 학기가 존재하고, 해당 학기에 ADMIN 권한을 가진 멤버들이 있다면 새 학기에 자동 등록
        if (previousSemester.isPresent()) {
            List<SemesterMember> previousAdminMembers =
                    semesterMemberRepository
                            .findBySemesterId(previousSemester.get().getId())
                            .stream()
                            .filter(sm -> sm.getMemberRole() == MemberRole.ADMIN)
                            .toList();

            // 이전 학기의 관리자들을 새 학기에 자동 등록
            for (SemesterMember previousAdminMember : previousAdminMembers) {
                SemesterMember newSemesterMember = SemesterMember.createAdminSemesterMember(
                        semester,
                        previousAdminMember.getMember(),
                        previousAdminMember.getMemberRole(),
                        previousAdminMember.getAdminRole(),
                        previousAdminMember.getAdminStartedAt());

                semesterMemberRepository.save(newSemesterMember);
            }
        }

        return new SemesterCreateResponse(semester.getId());
    }

    @Transactional
    public void updateSemester(Long semesterId, SemesterUpdateRequest request) {
        Semester semester = semesterRepository
                .findById(semesterId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        semester.update(
                request.getYear(),
                request.getSemesterType(),
                request.getStartDate(),
                request.getEndDate(),
                request.getSemesterStatus());
    }

    public List<SemesterSimpleResponse> getAllSemesters() {
        return semesterRepository.findAll().stream()
                .map(SemesterSimpleResponse::of)
                .toList();
    }
}
