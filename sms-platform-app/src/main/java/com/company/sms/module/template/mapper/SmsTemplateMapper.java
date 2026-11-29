package com.company.sms.module.template.mapper;

import com.company.sms.module.template.model.SmsTemplate;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface SmsTemplateMapper {

    String COLUMNS = "id, app_id, name, type, content, status";

    @Select("SELECT " + COLUMNS + " FROM sms_template WHERE app_id = #{appId} ORDER BY id DESC")
    @Results(id = "templateResult", value = {
        @Result(column = "id", property = "id", id = true),
        @Result(column = "app_id", property = "appId"),
        @Result(column = "name", property = "name"),
        @Result(column = "type", property = "type"),
        @Result(column = "content", property = "content"),
        @Result(column = "status", property = "status")
    })
    List<SmsTemplate> listByApp(@Param("appId") long appId);

    @Select("SELECT " + COLUMNS + " FROM sms_template WHERE id = #{id}")
    @ResultMap("templateResult")
    SmsTemplate findById(@Param("id") long id);

    @Insert("INSERT INTO sms_template(app_id, name, type, content, status) " +
            "VALUES(#{appId}, #{name}, #{type}, #{content}, 1)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SmsTemplate template);
}
