package com.hiarc.Hiting.domain.hiting.dto.view;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@AllArgsConstructor
@NoArgsConstructor
public class WrapDivListDTO {
    private int streakRatio;
    private List<RankingDTO> rankingList;
}
