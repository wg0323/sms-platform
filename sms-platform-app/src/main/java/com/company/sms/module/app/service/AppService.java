package com.company.sms.module.app.service;

import com.company.sms.common.PageResult;
import com.company.sms.module.app.model.AppDtos.AppCreateRequest;
import com.company.sms.module.app.model.AppDtos.AppSecretView;
import com.company.sms.module.app.model.AppDtos.AppView;
import com.company.sms.module.app.model.SmsApp;

public interface AppService {

    SmsApp requireByKey(String appKey);

    SmsApp requireById(long id);

    AppSecretView create(AppCreateRequest request);

    AppSecretView resetSecret(long id);

    void update(long id, AppCreateRequest request);

    void updateStatus(long id, int status);

    void delete(long id);

    PageResult<AppView> list(int page, int size);
}
