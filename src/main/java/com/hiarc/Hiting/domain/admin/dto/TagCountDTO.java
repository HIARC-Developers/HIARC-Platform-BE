package com.hiarc.Hiting.domain.admin.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class TagCountDTO {

    private int count;

    private List<SolvedTagDTO> items;
}
