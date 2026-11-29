package com.company.sms.module.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "管理端-登录", description = "管理员登录、当前登录人查询")
@RestController
@RequestMapping("/admin/api/auth")
public class AdminAuthController {

    private final AuthenticationManager authenticationManager;

    public AdminAuthController(AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    @Operation(summary = "管理员登录", description = "校验用户名密码并建立会话；失败返回 401")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "登录成功，返回用户名与角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "用户名或密码错误")
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest req, HttpServletRequest httpReq) {
        try {
            Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.username(), req.password()));
            SecurityContextHolder.getContext().setAuthentication(auth);
            HttpSession session = httpReq.getSession(true);
            session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                SecurityContextHolder.getContext());
            return ResponseEntity.ok(new LoginResult(auth.getName(), authorities(auth)));
        } catch (org.springframework.security.core.AuthenticationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ErrorResult("用户名或密码错误"));
        }
    }

    @Operation(summary = "查询当前登录人", description = "返回当前会话的用户名与角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功")
    @GetMapping("/me")
    public LoginResult me(Authentication authentication) {
        return new LoginResult(authentication.getName(), authorities(authentication));
    }

    private List<String> authorities(Authentication authentication) {
        return authentication.getAuthorities().stream().map(a -> a.getAuthority()).toList();
    }

    @Schema(description = "登录请求")
    public record LoginRequest(
        @Schema(description = "用户名", example = "admin") String username,
        @Schema(description = "密码", example = "admin123") String password) {
    }

    @Schema(description = "登录结果")
    public record LoginResult(
        @Schema(description = "用户名", example = "admin") String username,
        @Schema(description = "角色列表", example = "[\"ROLE_ADMIN\"]") List<String> roles) {
    }

    @Schema(description = "错误信息")
    public record ErrorResult(
        @Schema(description = "错误描述", example = "用户名或密码错误") String message) {
    }
}
