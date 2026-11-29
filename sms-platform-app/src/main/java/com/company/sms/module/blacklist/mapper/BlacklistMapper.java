package com.company.sms.module.blacklist.mapper;

import com.company.sms.module.blacklist.model.SmsBlacklist;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface BlacklistMapper {

    String COLUMNS = "id, scope, app_id, type_scope, phone_hash, reason, expires_at";

    @Select("SELECT " + COLUMNS + " FROM sms_blacklist WHERE phone_hash = #{phoneHash} " +
            "AND (expires_at IS NULL OR expires_at > NOW())")
    @Results(id = "blacklistResult", value = {
        @Result(column = "id", property = "id", id = true),
        @Result(column = "scope", property = "scope"),
        @Result(column = "app_id", property = "appId"),
        @Result(column = "type_scope", property = "typeScope"),
        @Result(column = "phone_hash", property = "phoneHash"),
        @Result(column = "reason", property = "reason"),
        @Result(column = "expires_at", property = "expiresAt")
    })
    List<SmsBlacklist> findActive(@Param("phoneHash") String phoneHash);

    @Insert("INSERT INTO sms_blacklist(scope, app_id, type_scope, phone_hash, reason, expires_at) " +
            "VALUES(#{scope}, #{appId}, #{typeScope}, #{phoneHash}, #{reason}, #{expiresAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SmsBlacklist row);

    @Select("SELECT " + COLUMNS + " FROM sms_blacklist ORDER BY id DESC LIMIT #{offset}, #{size}")
    @ResultMap("blacklistResult")
    List<SmsBlacklist> page(@Param("offset") int offset, @Param("size") int size);

    @Select("SELECT COUNT(*) FROM sms_blacklist")
    long count();

    @Delete("DELETE FROM sms_blacklist WHERE id = #{id}")
    int delete(@Param("id") long id);
}
