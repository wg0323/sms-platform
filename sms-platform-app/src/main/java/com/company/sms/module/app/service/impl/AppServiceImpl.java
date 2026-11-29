package com.company.sms.module.app.service.impl;

import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.PageResult;
import com.company.sms.module.app.model.AppDtos.AppCreateRequest;
import com.company.sms.module.app.model.AppDtos.AppSecretView;
import com.company.sms.module.app.model.AppDtos.AppView;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.app.mapper.SmsAppMapper;
import com.company.sms.infra.crypto.SecretCipher;
import com.company.sms.module.app.service.AppService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AppServiceImpl implements AppService {

    private final SmsAppMapper mapper;
    private final SecretCipher cipher;
    private final SecureRandom random = new SecureRandom();
    private final ObjectMapper json = new ObjectMapper();

    @Override
    public SmsApp requireByKey(String appKey) {
        SmsApp app = mapper.findByKey(appKey);
        if (app == null || app.status == null || app.status != 1) {
            throw new BizException(ErrorCode.APP_NOT_FOUND);
        }
        return app;
    }

    @Override
    public SmsApp requireById(long id) {
        SmsApp app = mapper.findById(id);
        if (app == null || app.status == null || app.status != 1) {
            throw new BizException(ErrorCode.APP_NOT_FOUND);
        }
        return app;
    }

    @Override
    @Transactional
    public AppSecretView create(AppCreateRequest r) {
        String appKey = "app_" + randomHex(16);
        String secret = randomHex(32);
        SmsApp app = new SmsApp();
        app.appName = r.appName();
        app.appKey = appKey;
        app.appSecretEnc = cipher.encrypt(secret);
        app.status = 1;
        app.routePolicy = jsonOrNull(r.routePolicy(), "routePolicy");
        app.quotaVerifyDaily = r.quotaVerifyDaily();
        app.quotaNotifyDaily = r.quotaNotifyDaily();
        app.quotaMarketingDaily = r.quotaMarketingDaily();
        app.qpsLimit = r.qpsLimit();
        app.captchaMode = r.captchaMode();
        app.callbackUrl = r.callbackUrl();
        app.allowedIps = jsonOrNull(r.allowedIps(), "allowedIps");
        app.remark = r.remark();
        mapper.insert(app);
        return new AppSecretView(app.id, appKey, secret);
    }

    @Override
    @Transactional
    public AppSecretView resetSecret(long id) {
        SmsApp app = requireExisting(id);
        String secret = randomHex(32);
        mapper.updateSecret(app.id, cipher.encrypt(secret));
        return new AppSecretView(app.id, app.appKey, secret);
    }

    @Override
    @Transactional
    public void update(long id, AppCreateRequest r) {
        SmsApp app = requireExisting(id);
        app.appName = r.appName();
        app.routePolicy = jsonOrNull(r.routePolicy(), "routePolicy");
        app.quotaVerifyDaily = r.quotaVerifyDaily();
        app.quotaNotifyDaily = r.quotaNotifyDaily();
        app.quotaMarketingDaily = r.quotaMarketingDaily();
        app.qpsLimit = r.qpsLimit();
        app.captchaMode = r.captchaMode();
        app.callbackUrl = r.callbackUrl();
        app.allowedIps = jsonOrNull(r.allowedIps(), "allowedIps");
        app.remark = r.remark();
        mapper.update(app);
    }

    @Override
    @Transactional
    public void updateStatus(long id, int status) {
        requireExisting(id);
        mapper.updateStatus(id, status);
    }

    @Override
    @Transactional
    public void delete(long id) {
        requireExisting(id);
        if (mapper.countReferences(id) > 0) {
            throw new BizException(ErrorCode.APP_IN_USE);
        }
        mapper.delete(id);
    }

    @Override
    public PageResult<AppView> list(int page, int size) {
        List<AppView> list = mapper.page(Math.max(0, (page - 1) * size), size).stream().map(a ->
            new AppView(a.id, a.appName, a.appKey, a.status, a.routePolicy, a.quotaVerifyDaily,
                a.quotaNotifyDaily, a.quotaMarketingDaily, a.qpsLimit, a.captchaMode,
                a.callbackUrl, a.allowedIps, a.remark)).toList();
        return new PageResult<>(list, (int) mapper.count());
    }

    private String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        random.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    /** 管理端按 ID 定位，停用的应用仍可编辑、启停或删除，不沿用业务侧的启用态校验。 */
    private SmsApp requireExisting(long id) {
        SmsApp app = mapper.findById(id);
        if (app == null) {
            throw new BizException(ErrorCode.APP_NOT_FOUND);
        }
        return app;
    }

    /** JSON 类型列不接受空字符串：空白转 NULL；非空白必须是合法 JSON，提前返回参数错误而不是落库时才报 500。 */
    private String jsonOrNull(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            json.readTree(value);
            return value;
        } catch (Exception e) {
            throw new BizException(ErrorCode.PARAM_INVALID, field + " 必须是合法 JSON");
        }
    }
}
