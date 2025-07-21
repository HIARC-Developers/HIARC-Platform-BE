package com.hiarc.hiarc.domain.announcement.domain;

import com.hiarc.hiarc.domain.announcement.domain.dao.AnnouncementRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
public class AnnouncementRepositoryTest {
    @Autowired
    private AnnouncementRepository announcementRepository;
}
