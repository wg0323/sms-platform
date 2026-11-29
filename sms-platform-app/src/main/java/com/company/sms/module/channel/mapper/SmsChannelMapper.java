package com.company.sms.module.channel.mapper;

import com.company.sms.module.channel.model.SmsChannel;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface SmsChannelMapper {

    String COLUMNS = "id, provider, name, config_enc, supported_types, priority, qps_limit, status";

    @Insert("INSERT INTO sms_channel(provider, name, config_enc, supported_types, priority, qps_limit, status) " +
            "VALUES(#{provider}, #{name}, #{configEnc}, #{supportedTypes}, #{priority}, #{qpsLimit}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SmsChannel channel);

    @Update("UPDATE sms_channel SET name=#{name}, config_enc=#{configEnc}, supported_types=#{supportedTypes}, " +
            "priority=#{priority}, qps_limit=#{qpsLimit}, status=#{status}, update_time=NOW() WHERE id=#{id}")
    int update(SmsChannel channel);

    @Update("UPDATE sms_channel SET status=#{status}, update_time=NOW() WHERE id=#{id}")
    int updateStatus(@Param("id") long id, @Param("status") int status);

    @Delete("DELETE FROM sms_channel WHERE id=#{id}")
    int delete(@Param("id") long id);

    @Select("SELECT (SELECT COUNT(*) FROM sms_template_channel WHERE channel_id=#{id})"
        + " + (SELECT COUNT(*) FROM sms_send_record WHERE channel_id=#{id})"
        + " + (SELECT COUNT(*) FROM sms_daily_stat WHERE channel_id=#{id})")
    long countReferences(@Param("id") long id);

    @Select("SELECT " + COLUMNS + " FROM sms_channel WHERE id = #{id}")
    @Results(id = "channelResult", value = {
        @Result(column = "id", property = "id", id = true),
        @Result(column = "provider", property = "provider"),
        @Result(column = "name", property = "name"),
        @Result(column = "config_enc", property = "configEnc"),
        @Result(column = "supported_types", property = "supportedTypes"),
        @Result(column = "priority", property = "priority"),
        @Result(column = "qps_limit", property = "qpsLimit"),
        @Result(column = "status", property = "status")
    })
    SmsChannel findById(@Param("id") long id);

    @Select("SELECT " + COLUMNS + " FROM sms_channel WHERE status = 1 ORDER BY priority, id")
    @ResultMap("channelResult")
    List<SmsChannel> listEnabled();

    @Select("SELECT " + COLUMNS + " FROM sms_channel ORDER BY priority, id")
    @ResultMap("channelResult")
    List<SmsChannel> listAll();
}
