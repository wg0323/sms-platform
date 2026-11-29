package com.company.sms.module.auth.service.impl;

import com.company.sms.module.auth.model.SysUser;
import com.company.sms.module.auth.mapper.SysUserMapper;
import com.company.sms.module.auth.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final SysUserMapper mapper;

    @Override
    public SysUser findByUsername(String username) {
        return mapper.findByUsername(username);
    }

    @Override
    public long count() {
        return mapper.count();
    }

    @Override
    public void create(String username, String bcryptHash, String role) {
        SysUser user = new SysUser();
        user.username = username;
        user.passwordHash = bcryptHash;
        user.role = role;
        mapper.insert(user);
    }
}
