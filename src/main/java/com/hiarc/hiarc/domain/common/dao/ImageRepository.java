package com.hiarc.hiarc.domain.common.dao;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.common.Image;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImageRepository extends JpaRepository<Image, Long> {

    List<Image> findAllByResourceKeyIn(List<String> resourceKeys);

    List<Image> findAllByAnnouncementId(Long announcementId);

    List<Image> findAllByAnnouncement(Announcement announcement);

    /** 공지 본문에 붙은 이미지 수. 목록 자체는 필요 없고 개수만 알리면 되는 경로(LinearSolve 공지 동기화)에서 쓴다. */
    long countByAnnouncementId(Long announcementId);
}
