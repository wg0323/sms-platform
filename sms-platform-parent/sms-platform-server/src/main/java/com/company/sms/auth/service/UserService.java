package com.company.sms.auth.service;

import com.company.sms.auth.entity.SysUser;

public interface UserService {

    SysUser findByUsername(String username);

    long count();

    void create(String username, String bcryptHash, String role);
}
