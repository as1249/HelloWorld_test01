package com.jnu.sam.common;

/**
 * 统一错误码。
 *
 * <p>错误码区分「参数问题 / 认证授权问题 / 资源状态问题 / 外部依赖问题」四类，
 * 便于表现层根据错误类型决定提示方式。</p>
 */
public enum ErrorCode {

    SUCCESS(0, "成功"),
    PARAM_INVALID(1001, "参数不合法"),
    UNAUTHORIZED(1002, "未认证或登录状态失效"),
    FORBIDDEN(1003, "权限不足"),
    NOT_FOUND(1004, "资源不存在"),
    CONFLICT(1005, "资源状态冲突"),
    ILLEGAL_STATE(1006, "当前状态不允许该操作"),
    EXTERNAL_FAILURE(1007, "外部依赖调用失败");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() { return code; }
    public String getMessage() { return message; }

    @Override
    public String toString() {
        return code + ":" + message;
    }
}
