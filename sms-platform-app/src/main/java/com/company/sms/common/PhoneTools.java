package com.company.sms.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

public final class PhoneTools {

    private static final int PHONE_LENGTH = 11;

    private PhoneTools() {
    }

    public static String mask(String phone) {
        return phone != null && phone.length() == PHONE_LENGTH
            ? phone.substring(0, 3) + "****" + phone.substring(7) : "***";
    }

    public static String hash(String phone, String pepper) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest((phone + ":" + pepper).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
