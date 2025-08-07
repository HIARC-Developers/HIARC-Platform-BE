package com.hiarc.hiarc.domain.announcement.dao;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long>, AnnouncementRepositoryCustom {}
