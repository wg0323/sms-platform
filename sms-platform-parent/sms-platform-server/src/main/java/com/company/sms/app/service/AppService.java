package com.company.sms.app.service;

import com.company.sms.common.PageResult;
import com.company.sms.app.dto.AppSaveDTO;
import com.company.sms.app.vo.AppSecretVO;
import com.company.sms.app.vo.AppVO;
import com.company.sms.app.entity.SmsApp;

public interface AppService {

    SmsApp requireByKey(String appKey);

    SmsApp requireById(long id);

    AppSecretVO create(AppSaveDTO request);

    AppSecretVO resetSecret(long id);

    void update(long id, AppSaveDTO request);

    void updateStatus(long id, int status);

    void delete(long id);

    PageResult<AppVO> list(int page, int size);
}
