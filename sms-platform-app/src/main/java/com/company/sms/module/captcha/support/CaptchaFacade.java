package com.company.sms.module.captcha.support;

import com.anji.captcha.model.common.ResponseModel;
import com.anji.captcha.model.vo.CaptchaVO;
import com.anji.captcha.service.CaptchaService;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Service;

@Service
@DependsOn("redisCaptchaCacheService")
public class CaptchaFacade {

    private static final String DEFAULT_TYPE = "blockPuzzle";
    private static final String SUCCESS_CODE = "0000";

    @Schema(description = "验证码挑战")
    public record Challenge(
        @Schema(description = "返回码，0000 表示成功") String repCode,
        @Schema(description = "返回描述") String repMsg,
        @Schema(description = "挑战数据，交由前端验证码组件渲染") Object repData) {
    }

    private final CaptchaService captchaService;

    public CaptchaFacade(CaptchaService captchaService) {
        this.captchaService = captchaService;
    }

    public Challenge get(String captchaType) {
        CaptchaVO vo = new CaptchaVO();
        vo.setCaptchaType(typeOf(captchaType));
        ResponseModel model = captchaService.get(vo);
        return new Challenge(model.getRepCode(), model.getRepMsg(), model.getRepData());
    }

    public boolean check(String captchaType, String captchaVerification) {
        CaptchaVO vo = new CaptchaVO();
        vo.setCaptchaType(typeOf(captchaType));
        vo.setCaptchaVerification(captchaVerification);
        return SUCCESS_CODE.equals(captchaService.check(vo).getRepCode());
    }

    private String typeOf(String captchaType) {
        return captchaType == null || captchaType.isBlank() ? DEFAULT_TYPE : captchaType;
    }
}
