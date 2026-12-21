package com.jnu.sam.service;

import com.jnu.sam.common.BizException;
import com.jnu.sam.common.Checks;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.domain.OperationLog;
import com.jnu.sam.domain.Permission;
import com.jnu.sam.domain.Role;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.repository.OperationLogRepository;
import com.jnu.sam.repository.UserRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 认证与授权服务。
 *
 * <p>负责登录校验、RBAC 权限判定、用户维护与口令变更。登录成功与失败均写入
 * 审计操作日志，满足「异常登录可追溯」的需求。</p>
 */
public class AuthService {

    private final UserRepository users;
    private final OperationLogRepository operationLogs;

    public AuthService(UserRepository users, OperationLogRepository operationLogs) {
        this.users = users;
        this.operationLogs = operationLogs;
    }

    public SysUser login(String username, String rawPassword, String clientIp) {
        String name = Checks.requireText(username, "用户名");
        String password = Checks.requireText(rawPassword, "密码");
        Optional<SysUser> candidate = users.findByUsername(name);
        if (!candidate.isPresent()) {
            operationLogs.save(OperationLog.system("LOGIN_FAILED",
                    "用户名 " + name + " 不存在，来源 " + clientIp));
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        SysUser user = candidate.get();
        if (!user.isEnabled()) {
            operationLogs.save(OperationLog.failure(user, "LOGIN", "SYS_USER",
                    "账号已禁用，来源 " + clientIp, "FAILED"));
            throw new BizException(ErrorCode.FORBIDDEN, "账号已被禁用，请联系管理员");
        }
        if (!user.verifyPassword(password)) {
            operationLogs.save(OperationLog.failure(user, "LOGIN", "SYS_USER",
                    "密码错误，来源 " + clientIp, "FAILED"));
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        user.recordLogin(Instant.now());
        users.save(user);
        operationLogs.save(OperationLog.of(user, "LOGIN", "SYS_USER", user.getId(),
                "登录成功，来源 " + clientIp));
        return user;
    }

    public static void checkPermission(SysUser user, Permission permission) {
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
        if (!user.isEnabled()) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号已被禁用");
        }
        if (!user.hasPermission(permission)) {
            throw new BizException(ErrorCode.FORBIDDEN, "缺少权限：" + permission.getLabel());
        }
    }

    public SysUser createUser(SysUser operator, String username, String displayName,
                              Role role, String rawPassword) {
        checkPermission(operator, Permission.USER_MANAGE);
        if (users.existsByUsername(username)) {
            throw new BizException(ErrorCode.CONFLICT, "用户名已存在：" + username);
        }
        SysUser user = SysUser.create(username, displayName, role, rawPassword);
        users.save(user);
        operationLogs.save(OperationLog.of(operator, "CREATE_USER", "SYS_USER", user.getId(),
                "创建用户 " + username + "，角色 " + role.getLabel()));
        return user;
    }

    public void changePassword(SysUser user, String oldPassword, String newPassword) {
        Checks.requireNotNull(user, "用户");
        user.changePassword(oldPassword, newPassword);
        users.save(user);
    }

    public List<SysUser> listUsers() {
        List<SysUser> result = new ArrayList<SysUser>(users.findAll());
        Collections.sort(result, new Comparator<SysUser>() {
            @Override
            public int compare(SysUser left, SysUser right) {
                return left.getUsername().compareTo(right.getUsername());
            }
        });
        return result;
    }

    public Optional<SysUser> findByUsername(String username) {
        return users.findByUsername(username);
    }
}
