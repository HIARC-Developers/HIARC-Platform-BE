package com.hiarc.hiarc.domain.common.dao;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.common.Attachment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findAllByAnnouncement(Announcement announcement);

    void deleteAllByAnnouncementId(Long announcementId);

    /** 공지에 달린 첨부 수. 개수만 필요한 경로(LinearSolve 공지 동기화)에서 쓴다. */
    long countByAnnouncementId(Long announcementId);
}
