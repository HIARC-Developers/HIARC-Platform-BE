package com.hiarc.hiarc.domain.award.application;

import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AwardService {

    private final AwardRepository awardRepository;
}
