package com.hiarc.hiarc.domain.study.dao;

import com.hiarc.hiarc.domain.study.domain.Study;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyRepository extends JpaRepository<Study, Long> {}
