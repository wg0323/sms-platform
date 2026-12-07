package com.company.sms.send.service;

import com.company.sms.app.entity.SmsApp;
import com.company.sms.send.dto.RouteTarget;

import java.util.List;

public interface RoutingService {

    List<RouteTarget> candidates(SmsApp app, long templateId);
}
