package com.company.sms.openapi.support;

import com.company.sms.app.entity.SmsApp;
import com.company.sms.framework.idempotency.CurrentUserProvider;
import com.company.sms.openapi.support.OpenApiAppContext;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

@Component
public class SecurityCurrentUserProvider implements CurrentUserProvider {

    @Override
    public String getUserId() {
        String appUserId = openApiAppUserId();
        if (appUserId != null) {
            return appUserId;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
            || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return authentication.getName();
    }

    private String openApiAppUserId() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return null;
        }
        Object app = attributes.getAttribute(OpenApiAppContext.ATTR_APP, RequestAttributes.SCOPE_REQUEST);
        if (app instanceof SmsApp smsApp) {
            return "app:" + smsApp.id;
        }
        return null;
    }
}
