package com.hiarc.hiarc.domain.semester.dao;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SemesterRepository extends JpaRepository<Semester, Long> {

    Optional<Semester> findBySemesterYearAndSemesterType(Integer semesterYear, SemesterType semesterType);

    Optional<Semester> findBySemesterStatus(ActiveStatus semesterStatus);

    // 현재 활성화된 학기 조회
    @Query(
            "SELECT s FROM Semester s WHERE s.semesterStatus = :status ORDER BY s.semesterYear DESC, s.semesterType DESC")
    Optional<Semester> findFirstBySemesterStatusOrderBySemesterYearDescSemesterTypeDesc(
            @Param("status") ActiveStatus status);
}
