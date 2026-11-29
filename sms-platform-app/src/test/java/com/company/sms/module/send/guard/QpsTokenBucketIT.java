package com.company.sms.module.send.guard;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("integration")
@Testcontainers
class QpsTokenBucketIT {

    @Container
    static final GenericContainer<?> REDIS =
        new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

    @Test
    void allows_capacity_then_denies() {
        LettuceConnectionFactory factory = new LettuceConnectionFactory(REDIS.getHost(), REDIS.getMappedPort(6379));
        factory.afterPropertiesSet();
        StringRedisTemplate redis = new StringRedisTemplate(factory);
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("lua/qps_token_bucket.lua"));
        script.setResultType(Long.class);

        Long first = redis.execute(script, List.of("freq:tb:it1"), "1", "2");
        Long second = redis.execute(script, List.of("freq:tb:it1"), "1", "2");
        Long third = redis.execute(script, List.of("freq:tb:it1"), "1", "2");

        assertThat(List.of(first, second, third)).containsExactly(1L, 1L, 0L);
        factory.destroy();
    }
}
