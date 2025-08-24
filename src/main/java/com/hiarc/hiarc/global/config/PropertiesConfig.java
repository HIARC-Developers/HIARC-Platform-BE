package com.hiarc.hiarc.global.config;

import com.hiarc.hiarc.global.properties.CookieProperties;
import com.hiarc.hiarc.global.properties.JwtProperties;
import com.hiarc.hiarc.global.properties.S3Properties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@EnableConfigurationProperties({CookieProperties.class, JwtProperties.class, S3Properties.class})
@Configuration
public class PropertiesConfig {}
