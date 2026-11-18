package edu.szu.score.service;

import edu.szu.score.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ⑦ 教师认证：账号由管理员预置，系统不提供任何自助注册方法。
 *
 * <p>在线教师人数直接由有效令牌数量得出，因此登录 +1、退出 -1，
 * 退出时令牌被移除，重复退出不会再递减。令牌仅保存在内存中，
 * 服务重启即全部失效（对应“令牌过期会使人数下降”的约定）。</p>
 */
@Service
public class AuthService {

    /** 预置教师账号；实际部署时应由配置或数据库注入，这里给出演示用默认账号 */
    private final Map<String, String> accounts;
    /** token -> 教师账号 */
    private final ConcurrentHashMap<String, String> tokens = new ConcurrentHashMap<>();

    public AuthService() {
        this(Map.of("teacher", "123456"));
    }

    public AuthService(Map<String, String> accounts) {
        if (accounts == null || accounts.isEmpty()) {
            throw new IllegalArgumentException("教师账号不能为空");
        }
        this.accounts = Map.copyOf(accounts);
    }

    /** 登录成功签发令牌，失败抛 401；不创建账号 */
    public String login(String account, String password) {
        if (account == null || account.isBlank()
                || password == null || !password.equals(accounts.get(account))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "账号或密码错误");
        }
        String token = UUID.randomUUID().toString().replace("-", "");
        tokens.put(token, account);
        return token;
    }

    /** 退出使令牌失效；重复退出不再递减在线人数（幂等） */
    public void logout(String authorization) {
        tokens.remove(extractToken(authorization));
    }

    /** 校验令牌并返回操作人账号，供操作日志使用 */
    public String requireAccount(String authorization) {
        String token = extractToken(authorization);
        String account = tokens.get(token);
        if (account == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "令牌无效或已过期");
        }
        return account;
    }

    /** 当前在线教师人数 */
    public int onlineCount() {
        return tokens.size();
    }

    private static String extractToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "缺少 Bearer 令牌");
        }
        String token = authorization.substring("Bearer ".length()).trim();
        if (token.isEmpty()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "令牌不能为空");
        }
        return token;
    }
}
