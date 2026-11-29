package com.company.sms.module.auth.mapper;

import com.company.sms.module.auth.model.SysUser;
import org.apache.ibatis.annotations.*;

@Mapper
public interface SysUserMapper {

    String COLUMNS = "id, username, password_hash, role, status";

    @Select("SELECT " + COLUMNS + " FROM sys_user WHERE username = #{username}")
    @Results(id = "userResult", value = {
        @Result(column = "id", property = "id", id = true),
        @Result(column = "username", property = "username"),
        @Result(column = "password_hash", property = "passwordHash"),
        @Result(column = "role", property = "role"),
        @Result(column = "status", property = "status")
    })
    SysUser findByUsername(@Param("username") String username);

    @Insert("INSERT INTO sys_user(username, password_hash, role, status) " +
            "VALUES(#{username}, #{passwordHash}, #{role}, 1)")
    int insert(SysUser user);

    @Select("SELECT COUNT(*) FROM sys_user")
    long count();
}
