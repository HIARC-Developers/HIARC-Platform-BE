package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.request.CheckAttendanceCodeRequest;
import com.hiarc.hiarc.domain.study.dto.response.CurrentStudyForAttendanceResponse;
import com.hiarc.hiarc.domain.study.dto.response.MyAssignmentStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.MyAttendanceStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.MyStudyDetailResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentStudyService {

    private final MemberRepository memberRepository;
    private final StudyRepository studyRepository;
    private final StudentRepository studentRepository;
    private final MemberUtil memberUtil;
    private final CacheManager cacheManager;

    @Transactional(readOnly = true)
    public MyAttendanceStatusResponse getMyAttendanceStatus(Long studyId) {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Student student = studentRepository
                .findByMemberAndStudy(member, study)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_MEMBER));

        // 주호 PR과 비교 후 Attendance 구조 수정
        return null;
    }

    @Transactional(readOnly = true)
    public MyAssignmentStatusResponse getMyAssignmentStatus(Long studyId) {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Student student = studentRepository
                .findByMemberAndStudy(member, study)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_MEMBER));

        return MyAssignmentStatusResponse.of(study, student);
    }

    @Transactional
    public void attendRound(Long studyId, Integer round) {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Student student = studentRepository
                .findByMemberAndStudy(member, study)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_MEMBER));

        // instructor가 어떤 라운드 출결번호를 시간 지정해서 생성했다고 가정.
        // 출결 입력 시간이 아니라면 예외
        // 출결 입력 시간이라면 통과
    }

    @Transactional(readOnly = true)
    public CurrentStudyForAttendanceResponse findCurrentStudyForAttendance() {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));
        List<Student> myStudentships =
                studentRepository.findByMemberIdAndApplicationStatus(memberId, ApplicationStatus.APPROVED);

        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();

        for (Student student : myStudentships) {
            Study study = student.getStudy();
            // 오늘이 스터디 요일이고, 스터디 시작 시간 근처인지 확인
            boolean isStudyDay = study.getScheduledDay().isScheduled(today.getDayOfWeek());
            boolean isStudyTime = now.isAfter(study.getStartTime())
                    && now.isBefore(study.getStartTime().plusHours(2));

            if (isStudyDay && isStudyTime) {
                // ✨ 라운드 계산 로직 호출
                int currentRound = calculateCurrentRound(study.getDateRange().getStartDate(), today);

                // 0보다 클 때만 (즉, 스터디가 시작되었을 때만) 유효한 것으로 처리
                if (currentRound > 0) {
                    return new CurrentStudyForAttendanceResponse(
                            study.getId(),
                            study.getName(),
                            currentRound,
                            study.getInstructor().getName());
                }
            }
        }
        // 출석 가능한 스터디가 없으면 예외 발생
        throw new GeneralException(ErrorStatus.STUDY_NOT_FOUND);
    }

    @Transactional
    public void checkAttendanceWithCode(CheckAttendanceCodeRequest request) {
        String cacheKey = "attendance:code:" + request.studyId() + ":" + request.round();
        Cache attendanceCache = cacheManager.getCache("attendanceCodes");

        // 캐시에서 key로 value(코드)를 가져옴
        String storedCode = attendanceCache.get(cacheKey, String.class);

        if (storedCode == null || !storedCode.equals(request.code())) {
            throw new GeneralException(ErrorStatus.INVALID_ATTENDANCE_CODE);
        }

        // 3. 코드가 일치하면 출석 처리
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));
        Student student = studentRepository
                .findByMemberIdAndStudyId(memberId, request.studyId())
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND));

        student.checkAttendance(request.round(), true); // WeeklyStatus 업데이트

        // 4. 한번 사용한 코드는 바로 삭제
        attendanceCache.evict(cacheKey);
    }

    @Transactional(readOnly = true)
    public MyStudyDetailResponse getMyStudyDetail(Long studyId) {
        // 1. 현재 사용자 정보와 스터디 정보 조회
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        // 2. 스터디 참여 정보(Student) 조회 -> WeeklyStatus를 가져오기 위함
        Student student = studentRepository
                .findByMemberAndStudy(member, study)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDENT_NOT_FOUND)); // 스터디에 참여하지 않은 경우 예외 처리

        // 3. 최종 DTO로 변환하여 반환
        return MyStudyDetailResponse.of(
                study,
                student.getAttendance().getStatusAsList(study.getTotalRound()),
                student.getAssignment().getStatusAsList(study.getTotalRound()));
    }

    private int calculateCurrentRound(LocalDate startDate, LocalDate currentDate) {
        // 현재 날짜가 시작일보다 이전이면 0을 반환 (아직 시작 안 함)
        if (currentDate.isBefore(startDate)) {
            return 0;
        }

        // 시작일로부터 며칠이 지났는지 계산
        long daysPassed = ChronoUnit.DAYS.between(startDate, currentDate);

        // 일수를 7로 나누어 라운드를 계산하고, 1을 더함 (1라운드부터 시작)
        return (int) (daysPassed / 7) + 1;
    }
}
