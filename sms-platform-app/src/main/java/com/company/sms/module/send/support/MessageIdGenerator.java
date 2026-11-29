package com.company.sms.module.send.support;

import java.security.SecureRandom;

public final class MessageIdGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int RANDOM_BOUND = 10000;

    private MessageIdGenerator() {
    }

    public static String next() {
        return "M" + System.currentTimeMillis() + String.format("%04d", RANDOM.nextInt(RANDOM_BOUND));
    }
}
