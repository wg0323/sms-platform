package com.company.sms.module.auth.security;

import com.company.sms.module.auth.model.SysUser;
import com.company.sms.module.auth.service.UserService;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class DbUserDetailsService implements UserDetailsService {

    private final UserService userService;

    public DbUserDetailsService(UserService userService) {
        this.userService = userService;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        SysUser user = userService.findByUsername(username);
        if (user == null || user.status == null || user.status != 1) {
            throw new UsernameNotFoundException(username);
        }
        return User.withUsername(user.username)
            .password(user.passwordHash)
            .roles(user.role)
            .build();
    }
}
