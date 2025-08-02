package com.hiarc.hiarc.domain.common;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Attachment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "attachment_id")
    private Long id;

    private Integer sortOrder;

    private String url;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "announcement_id")
    private Announcement announcement;

    @Builder(access = AccessLevel.PRIVATE)
    private Attachment(Integer sortOrder, String url, Announcement announcement) {
        this.sortOrder = sortOrder;
        this.url = url;
        this.announcement = announcement;
    }

    public static Attachment createAttachment(Integer sortOrder, String url, Announcement announcement) {
        return Attachment.builder()
                .sortOrder(sortOrder)
                .url(url)
                .announcement(announcement)
                .build();
    }
}
