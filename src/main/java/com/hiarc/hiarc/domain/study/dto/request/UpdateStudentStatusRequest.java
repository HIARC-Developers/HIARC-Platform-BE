package com.hiarc.hiarc.domain.study.dto.request;

import com.hiarc.hiarc.domain.study.dto.response.RoundStatusDto;
import java.util.List;

public record UpdateStudentStatusRequest(List<RoundStatusDto> roundStatuses) {}
