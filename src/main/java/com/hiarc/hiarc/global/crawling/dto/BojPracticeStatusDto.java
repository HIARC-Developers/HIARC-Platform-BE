package com.hiarc.hiarc.global.crawling.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class BojPracticeStatusDto {
    private String bojHandle;
    private List<Integer> solvedProblems;
}
