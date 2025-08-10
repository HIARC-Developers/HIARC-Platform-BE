package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.dao.StudyMemberRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyMember;
import com.hiarc.hiarc.domain.study.dto.response.MyAssignmentStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.MyAttendanceStatusResponse;
import com.hiarc.hiarc.global.util.MemberUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentStudyService {

    private final MemberRepository memberRepository;
    private final StudyRepository studyRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final MemberUtil memberUtil;

    @Transactional(readOnly = true)
    public MyAttendanceStatusResponse getMyAttendanceStatus(Long studyId) {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));
        Member member = memberRepository.findById(memberId).orElseThrow(() -> new RuntimeException("Member not found"));

        Study study = studyRepository.findById(studyId).orElseThrow(() -> new RuntimeException("Study not found"));

        StudyMember studyMember = studyMemberRepository
                .findByMemberAndStudy(member, study)
                .orElseThrow(() -> new RuntimeException("소속 스터디가 아닙니다."));

        // 주호 PR과 비교 후 Attendance 구조 수정
        return null;
    }

    @Transactional(readOnly = true)
    public MyAssignmentStatusResponse getMyAssignmentStatus(Long studyId) {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));
        Member member = memberRepository.findById(memberId).orElseThrow(() -> new RuntimeException("Member not found"));

        Study study = studyRepository.findById(studyId).orElseThrow(() -> new RuntimeException("Study not found"));

        StudyMember studyMember = studyMemberRepository
                .findByMemberAndStudy(member, study)
                .orElseThrow(() -> new RuntimeException("소속 스터디가 아닙니다."));

        // 주호 PR과 비교 후 Assignment 구조 수정
        return null;
    }

    @Transactional
    public void attendRound(Long studyId, Integer round) {
        Long memberId = memberUtil.getCurrentMemberId().orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));
        Member member = memberRepository.findById(memberId).orElseThrow(() -> new RuntimeException("Member not found"));

        Study study = studyRepository.findById(studyId).orElseThrow(() -> new RuntimeException("Study not found"));

        StudyMember studyMember = studyMemberRepository
                .findByMemberAndStudy(member, study)
                .orElseThrow(() -> new RuntimeException("소속 스터디가 아닙니다."));

        // instructor가 어떤 주차 출결번호를 시간 지정해서 생성했다고 가정.
        // 출결 입력 시간이 아니라면 예외
        // 출결 입력 시간이라면 통과
    }
}
