package com.company.sms.send.service;

import com.company.sms.app.entity.SmsApp;
import com.company.sms.send.vo.SendOutcomeVO;
import com.company.sms.send.dto.SendRequestDTO;
import com.company.sms.send.entity.SmsSendRecord;

import java.util.Optional;

public interface SendService {

    SendOutcomeVO send(SmsApp app, SendRequestDTO request);

    SendOutcomeVO dispatchExisting(SmsApp app, SmsSendRecord record);

    Optional<SendOutcomeVO> queryStatus(long appId, String messageId);

    Optional<SendOutcomeVO> findReplay(long appId, String requestId, String phone, String templateId);
}
