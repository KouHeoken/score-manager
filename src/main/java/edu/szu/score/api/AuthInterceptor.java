package edu.szu.score.api;

import edu.szu.score.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 除登录接口外统一校验 Bearer 令牌，并把当前教师账号写入请求属性，
 * 供 ⑤ 修改成绩时记录操作人。
 */
public class AuthInterceptor implements HandlerInterceptor {

    /** Controller 通过 @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) 取操作人 */
    public static final String ACCOUNT_ATTRIBUTE = "teacherAccount";

    private final AuthService auth;

    public AuthInterceptor(AuthService auth) {
        this.auth = auth;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String account = auth.requireAccount(request.getHeader("Authorization"));
        request.setAttribute(ACCOUNT_ATTRIBUTE, account);
        return true;
    }
}
