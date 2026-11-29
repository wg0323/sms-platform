package com.company.sms.module.channel.spi;

import com.company.sms.common.model.Provider;
import com.company.sms.common.model.SendCommand;
import com.company.sms.common.model.SendResult;
import com.company.sms.common.model.StatusResult;

import java.time.LocalDate;
import java.util.Map;

public interface SmsChannelAdapter {

    Provider provider();

    SendResult send(Map<String, String> credential, SendCommand command);

    default StatusResult queryStatus(Map<String, String> credential, String providerMsgId,
                                     String phone, LocalDate sendDate) {
        return StatusResult.unknown();
    }
}
