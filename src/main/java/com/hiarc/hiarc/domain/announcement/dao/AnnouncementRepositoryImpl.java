package com.hiarc.hiarc.domain.announcement.dao;

import static com.hiarc.hiarc.domain.announcement.domain.QAnnouncement.announcement;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

@Repository
@RequiredArgsConstructor
public class AnnouncementRepositoryImpl implements AnnouncementRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<Announcement> search(AnnouncementType type, String query, Pageable pageable) {
        BooleanBuilder builder = new BooleanBuilder();

        if (type != null) {
            builder.and(announcement.announcementType.eq(type));
        }
        if (StringUtils.hasText(query)) {
            builder.and(announcement.title.contains(query));
        }

        List<Announcement> content = queryFactory
                .selectFrom(announcement)
                .where(builder)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        JPAQuery<Long> countQuery =
                queryFactory.select(announcement.count()).from(announcement).where(builder);

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }
}
