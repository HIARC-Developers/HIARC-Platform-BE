package com.hiarc.hiarc.domain.announcement.dao;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AnnouncementRepositoryCustom {
    Page<Announcement> search(AnnouncementType type, String query, Pageable pageable);
}
