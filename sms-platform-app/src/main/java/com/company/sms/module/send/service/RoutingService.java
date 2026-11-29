package com.company.sms.module.send.service;

import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.send.model.RouteTarget;

import java.util.List;

public interface RoutingService {

    List<RouteTarget> candidates(SmsApp app, long templateId);
}
