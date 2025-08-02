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
public class Image {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "image_id")
    private Long id;

    private Integer sortOrder;

    private String resourceKey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "announcement_id")
    private Announcement announcement;

    @Builder(access = AccessLevel.PRIVATE)
    private Image(Integer sortOrder, String resourceKey, Announcement announcement) {
        this.sortOrder = sortOrder;
        this.resourceKey = resourceKey;
        this.announcement = announcement;
    }

    public static Image createOrphanImage(String resourceKey) {
        return Image.builder().resourceKey(resourceKey).build();
    }

    public void setAnnouncementWithOrder(Integer sortOrder, Announcement announcement) {
        this.sortOrder = sortOrder;
        this.announcement = announcement;
    }
}
