package com.hiarc.hiarc.domain.announcement.domain;

import lombok.Getter;
import org.springframework.data.domain.Page;

@Getter
public class PageInfo {
    private final int currentPage;
    private final int pageSize;
    private final long totalElements;
    private final int totalPages;

    public PageInfo(Page<?> page) {
        this.currentPage = page.getNumber() + 1;
        this.pageSize = page.getSize();
        this.totalElements = page.getTotalElements();
        this.totalPages = page.getTotalPages();
    }
}
