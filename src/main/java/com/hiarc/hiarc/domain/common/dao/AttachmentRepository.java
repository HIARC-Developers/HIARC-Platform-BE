package com.hiarc.hiarc.domain.common.dao;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.common.Attachment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findAllByAnnouncement(Announcement announcement);

    void deleteAllByAnnouncementId(Long announcementId);
}
