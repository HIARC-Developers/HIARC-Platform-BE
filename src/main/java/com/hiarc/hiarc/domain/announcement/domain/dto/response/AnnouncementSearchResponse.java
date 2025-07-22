package com.hiarc.hiarc.domain.announcement.domain.dto.response;

import com.hiarc.hiarc.domain.announcement.domain.PageInfo;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class AnnouncementSearchResponse {
    private List<AnnouncementListResponse> notices;
    private PageInfo pageInfo;
}
