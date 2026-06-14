package com.example.booking.global.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.core.env.Environment;
import org.springframework.core.io.Resource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * redisson.yml을 읽어 RedissonClient 빈을 생성한다.
 */
@Configuration
public class RedissonConfig {

    private final Environment environment;
    private final Resource redissonConfig;

    public RedissonConfig(Environment environment,
                          @org.springframework.beans.factory.annotation.Value("classpath:redisson.yml") Resource redissonConfig) {
        this.environment = environment;
        this.redissonConfig = redissonConfig;
    }

    @Bean(destroyMethod = "shutdown")
    public RedissonClient redissonClient() throws IOException {
        String yaml = StreamUtils.copyToString(redissonConfig.getInputStream(), StandardCharsets.UTF_8);
        String resolved = environment.resolvePlaceholders(yaml);
        Config config = Config.fromYAML(resolved);
        return Redisson.create(config);
    }
}