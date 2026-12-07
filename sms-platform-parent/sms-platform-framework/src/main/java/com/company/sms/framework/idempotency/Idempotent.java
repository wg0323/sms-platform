package com.company.sms.framework.idempotency;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {

    /** 幂等作用域，默认「类名.方法名」 */
    String scope() default "";

    /** 应急豁免，常规写接口不得关闭 */
    boolean enabled() default true;
}
