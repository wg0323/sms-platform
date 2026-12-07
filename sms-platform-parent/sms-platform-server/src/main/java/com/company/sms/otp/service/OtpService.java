package com.company.sms.otp.service;

import com.company.sms.app.entity.SmsApp;
import com.company.sms.otp.dto.OtpSendDTO;
import com.company.sms.otp.vo.VerifyResultVO;
import com.company.sms.send.vo.SendOutcomeVO;

public interface OtpService {

    SendOutcomeVO send(SmsApp app, OtpSendDTO command);

    VerifyResultVO verify(SmsApp app, String phone, String scene, String code);
}
