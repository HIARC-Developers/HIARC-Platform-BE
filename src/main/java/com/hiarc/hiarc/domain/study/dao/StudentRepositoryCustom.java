package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.study.domain.Student;
import java.util.List;

public interface StudentRepositoryCustom {
    List<Student> findStudyMembersWithDetails(Long studyId);
}
