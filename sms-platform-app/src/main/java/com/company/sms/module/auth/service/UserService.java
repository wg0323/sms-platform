package com.company.sms.module.auth.service;

import com.company.sms.module.auth.model.SysUser;

public interface UserService {

    SysUser findByUsername(String username);

    long count();

    void create(String username, String bcryptHash, String role);
}
