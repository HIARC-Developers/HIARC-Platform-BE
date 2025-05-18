package com.hiarc.Hiting.domain.hiting.repository;

import com.hiarc.Hiting.domain.admin.entity.Students;
import com.hiarc.Hiting.domain.hiting.entity.Solved;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SolvedRepository extends JpaRepository<Solved, Long> {
    List<Solved> findAllByStudents(Students student);

    List<Solved> findAllByStudentsIn(List<Students> allStudents);
}
