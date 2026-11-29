package com.company.sms.module.template.mapper;

import com.company.sms.module.template.model.SmsTemplateChannel;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface SmsTemplateChannelMapper {

    String COLUMNS = "id, template_id, channel_id, provider_template_id, sign_name";

    @Insert("INSERT INTO sms_template_channel(template_id, channel_id, provider_template_id, sign_name) " +
            "VALUES(#{templateId}, #{channelId}, #{providerTemplateId}, #{signName}) " +
            "ON DUPLICATE KEY UPDATE provider_template_id=VALUES(provider_template_id), " +
            "sign_name=VALUES(sign_name), update_time=NOW()")
    int insert(SmsTemplateChannel binding);

    @Select("SELECT " + COLUMNS + " FROM sms_template_channel WHERE template_id = #{templateId}")
    @Results(id = "templateChannelResult", value = {
        @Result(column = "id", property = "id", id = true),
        @Result(column = "template_id", property = "templateId"),
        @Result(column = "channel_id", property = "channelId"),
        @Result(column = "provider_template_id", property = "providerTemplateId"),
        @Result(column = "sign_name", property = "signName")
    })
    List<SmsTemplateChannel> listByTemplate(@Param("templateId") long templateId);
}
