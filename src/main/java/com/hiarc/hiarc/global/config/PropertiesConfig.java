package com.hiarc.hiarc.global.config;

import com.hiarc.hiarc.global.properties.CookieProperties;
import com.hiarc.hiarc.global.properties.EmailVerificationProperties;
import com.hiarc.hiarc.global.properties.JwtProperties;
import com.hiarc.hiarc.global.properties.LinearSolvePartnerProperties;
import com.hiarc.hiarc.global.properties.MailProperties;
import com.hiarc.hiarc.global.properties.OfficialAccountProperties;
import com.hiarc.hiarc.global.properties.RatingRefreshProperties;
import com.hiarc.hiarc.global.properties.S3Properties;
import com.hiarc.hiarc.global.properties.SignupDraftProperties;
import com.hiarc.hiarc.global.properties.SolvedAcProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@EnableConfigurationProperties({
    CookieProperties.class,
    JwtProperties.class,
    S3Properties.class,
    LinearSolvePartnerProperties.class,
    MailProperties.class,
    EmailVerificationProperties.class,
    OfficialAccountProperties.class,
    SignupDraftProperties.class,
    SolvedAcProperties.class,
    RatingRefreshProperties.class
})
@Configuration
public class PropertiesConfig {}
