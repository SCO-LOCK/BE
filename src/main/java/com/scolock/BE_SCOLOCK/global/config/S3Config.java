package com.scolock.BE_SCOLOCK.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
public class S3Config {

    @Bean
    @Lazy
    S3Client s3Client() {
        return S3Client.create();
    }
}
