package com.company.sms.module.send.service;

import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.send.model.SendOutcome;
import com.company.sms.module.send.model.SendRequest;
import com.company.sms.module.send.model.SmsSendRecord;

import java.util.Optional;

public interface SendService {

    SendOutcome send(SmsApp app, SendRequest request);

    SendOutcome dispatchExisting(SmsApp app, SmsSendRecord record);

    Optional<SendOutcome> queryStatus(long appId, String messageId);

    Optional<SendOutcome> findReplay(long appId, String requestId, String phone, String templateId);
}
