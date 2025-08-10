package com.hiarc.hiarc.domain.common.dao;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.common.Attachment;
import java.util.List;
import org.springframework.data.repository.CrudRepository;

public interface AttachmentRepository extends CrudRepository<Attachment, Long> {

    List<Attachment> findAllByAnnouncement(Announcement announcement);

    void deleteAllByAnnouncementId(Long announcementId);
}
