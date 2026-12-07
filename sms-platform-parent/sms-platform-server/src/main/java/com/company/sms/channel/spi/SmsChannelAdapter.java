package com.company.sms.channel.spi;

import com.company.sms.common.spi.Provider;
import com.company.sms.common.dto.SendCommand;
import com.company.sms.common.dto.SendResult;
import com.company.sms.common.dto.StatusResult;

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
