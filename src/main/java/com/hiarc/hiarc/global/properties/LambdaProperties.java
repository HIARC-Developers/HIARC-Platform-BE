package com.hiarc.hiarc.global.properties;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aws.lambda")
public record LambdaProperties(Map<String, String> functions) {}
