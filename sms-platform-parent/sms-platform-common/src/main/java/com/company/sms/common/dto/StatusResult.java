package com.company.sms.common.dto;

public record StatusResult(State state, String errorText) {

    public enum State { SUCCESS, FAILED, UNKNOWN }

    public static StatusResult unknown() {
        return new StatusResult(State.UNKNOWN, null);
    }
}
