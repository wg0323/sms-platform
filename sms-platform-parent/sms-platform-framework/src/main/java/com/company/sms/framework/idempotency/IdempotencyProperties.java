package com.company.sms.framework.idempotency;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "idempotent")
public class IdempotencyProperties {

    /** key 最小长度 */
    private int minKeyLength = 8;

    /** key 最大长度 */
    private int maxKeyLength = 128;

    /** INPROGRESS 存活时间，必须大于业务最长耗时 */
    private Duration inProgressTtl = Duration.ofSeconds(30);

    /** COMPLETED 保留时间，即重放窗口 */
    private Duration completedTtl = Duration.ofHours(24);

    /** 可缓存结果的上限（字节），超出时不缓存结果 */
    private int maxResultBytes = 64 * 1024;
}
