package com.company.sms.auth.service.impl;

import com.company.sms.auth.entity.SysUser;
import com.company.sms.auth.mapper.SysUserMapper;
import com.company.sms.auth.service.UserService;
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
