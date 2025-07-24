package com.hiarc.hiarc.domain.study.application;

import static org.mockito.Mockito.verify;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.study.dao.StudyMemberRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StudyServiceTest {

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private StudyMemberRepository studyMemberRepository;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private SemesterRepository semesterRepository;

    @InjectMocks
    private StudyService studyService;

    @Test
    @DisplayName("스터디 생성")
    void createStudy() {
        // given
        CreateStudyRequest request = new CreateStudyRequest();

        // when
        studyService.createStudy(request);

        // then
        verify(studyRepository).save(Mockito.any());
    }
}
