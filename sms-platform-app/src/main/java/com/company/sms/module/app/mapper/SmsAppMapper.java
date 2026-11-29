package com.company.sms.module.app.mapper;

import com.company.sms.module.app.model.SmsApp;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface SmsAppMapper {

    String COLUMNS = "id, app_name, app_key, app_secret_enc, status, route_policy, quota_verify_daily, "
        + "quota_notify_daily, quota_marketing_daily, qps_limit, captcha_mode, callback_url, "
        + "callback_secret_enc, allowed_ips, remark";

    @Select("SELECT " + COLUMNS + " FROM sms_app WHERE app_key = #{appKey}")
    @Results(id = "appResult", value = {
        @Result(column = "id", property = "id", id = true),
        @Result(column = "app_name", property = "appName"),
        @Result(column = "app_key", property = "appKey"),
        @Result(column = "app_secret_enc", property = "appSecretEnc"),
        @Result(column = "status", property = "status"),
        @Result(column = "route_policy", property = "routePolicy"),
        @Result(column = "quota_verify_daily", property = "quotaVerifyDaily"),
        @Result(column = "quota_notify_daily", property = "quotaNotifyDaily"),
        @Result(column = "quota_marketing_daily", property = "quotaMarketingDaily"),
        @Result(column = "qps_limit", property = "qpsLimit"),
        @Result(column = "captcha_mode", property = "captchaMode"),
        @Result(column = "callback_url", property = "callbackUrl"),
        @Result(column = "callback_secret_enc", property = "callbackSecretEnc"),
        @Result(column = "allowed_ips", property = "allowedIps"),
        @Result(column = "remark", property = "remark")
    })
    SmsApp findByKey(@Param("appKey") String appKey);

    @Select("SELECT " + COLUMNS + " FROM sms_app WHERE id = #{id}")
    @ResultMap("appResult")
    SmsApp findById(@Param("id") long id);

    @Insert("INSERT INTO sms_app(app_name, app_key, app_secret_enc, status, route_policy, " +
            "quota_verify_daily, quota_notify_daily, quota_marketing_daily, qps_limit, captcha_mode, " +
            "callback_url, callback_secret_enc, allowed_ips, remark) VALUES(#{appName}, #{appKey}, " +
            "#{appSecretEnc}, #{status}, #{routePolicy}, #{quotaVerifyDaily}, #{quotaNotifyDaily}, " +
            "#{quotaMarketingDaily}, #{qpsLimit}, #{captchaMode}, #{callbackUrl}, #{callbackSecretEnc}, " +
            "#{allowedIps}, #{remark})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SmsApp app);

    @Update("UPDATE sms_app SET app_name=#{appName}, status=#{status}, route_policy=#{routePolicy}, " +
            "quota_verify_daily=#{quotaVerifyDaily}, quota_notify_daily=#{quotaNotifyDaily}, " +
            "quota_marketing_daily=#{quotaMarketingDaily}, qps_limit=#{qpsLimit}, captcha_mode=#{captchaMode}, " +
            "callback_url=#{callbackUrl}, allowed_ips=#{allowedIps}, remark=#{remark}, " +
            "update_time=NOW() WHERE id=#{id}")
    int update(SmsApp app);

    @Update("UPDATE sms_app SET app_secret_enc=#{enc}, update_time=NOW() WHERE id=#{id}")
    int updateSecret(@Param("id") long id, @Param("enc") String enc);

    @Update("UPDATE sms_app SET callback_secret_enc=#{enc}, update_time=NOW() WHERE id=#{id}")
    int updateCallbackSecret(@Param("id") long id, @Param("enc") String enc);

    @Update("UPDATE sms_app SET status=#{status}, update_time=NOW() WHERE id=#{id}")
    int updateStatus(@Param("id") long id, @Param("status") int status);

    @Delete("DELETE FROM sms_app WHERE id=#{id}")
    int delete(@Param("id") long id);

    @Select("SELECT (SELECT COUNT(*) FROM sms_template WHERE app_id=#{id})"
        + " + (SELECT COUNT(*) FROM sms_send_record WHERE app_id=#{id})"
        + " + (SELECT COUNT(*) FROM sms_batch WHERE app_id=#{id})"
        + " + (SELECT COUNT(*) FROM sms_verify_record WHERE app_id=#{id})"
        + " + (SELECT COUNT(*) FROM sms_blacklist WHERE app_id=#{id})"
        + " + (SELECT COUNT(*) FROM sms_daily_stat WHERE app_id=#{id})")
    long countReferences(@Param("id") long id);

    @Select("SELECT " + COLUMNS + " FROM sms_app ORDER BY id DESC LIMIT #{offset}, #{size}")
    @ResultMap("appResult")
    List<SmsApp> page(@Param("offset") int offset, @Param("size") int size);

    @Select("SELECT COUNT(*) FROM sms_app")
    long count();
}
