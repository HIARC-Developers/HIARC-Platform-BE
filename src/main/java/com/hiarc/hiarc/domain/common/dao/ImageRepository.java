package com.hiarc.hiarc.domain.common.dao;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.common.Image;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImageRepository extends JpaRepository<Image, Long> {

    List<Image> findAllByResourceKeyIn(List<String> resourceKeys);

    List<Image> findAllByAnnouncementId(Long announcementId);

    List<Image> findAllByAnnouncement(Announcement announcement);
}
