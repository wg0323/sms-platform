package com.company.sms.module.otp.mapper;

import com.company.sms.module.otp.model.SmsVerifyRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;

@Mapper
public interface VerifyRecordMapper {

    @Insert("INSERT INTO sms_verify_record(app_id, phone_enc, phone_mask, phone_hash, scene, action, result) " +
            "VALUES(#{appId}, #{phoneEnc}, #{phoneMask}, #{phoneHash}, #{scene}, #{action}, #{result})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SmsVerifyRecord record);
}
