package com.hiarc.hiarc.domain.rating.dto.request;

import java.time.LocalDateTime;

public record RatingEventUpdateRequest(String description, LocalDateTime seasonStartAt, LocalDateTime seasonEndAt) {}
