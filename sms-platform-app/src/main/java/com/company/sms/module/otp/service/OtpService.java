package com.company.sms.module.otp.service;

import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.otp.model.OtpSendCommand;
import com.company.sms.module.otp.model.VerifyResult;
import com.company.sms.module.send.model.SendOutcome;

public interface OtpService {

    SendOutcome send(SmsApp app, OtpSendCommand command);

    VerifyResult verify(SmsApp app, String phone, String scene, String code);
}
