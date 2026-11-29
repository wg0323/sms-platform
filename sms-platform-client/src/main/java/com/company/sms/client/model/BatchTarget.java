package com.company.sms.client.model;

import java.util.Map;

public class BatchTarget {

    public final String phone;
    public final Map<String, String> params;

    public BatchTarget(String phone, Map<String, String> params) {
        this.phone = phone;
        this.params = params;
    }
}
