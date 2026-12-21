package com.jnu.sam.common;

/**
 * 业务异常。
 *
 * <p>所有可预期的业务失败都以本异常向上抛出，由控制台或 Web 控制器统一转换为
 * {@link Result}，避免在各层重复编写错误处理逻辑。</p>
 */
public class BizException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final ErrorCode errorCode;

    public BizException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage());
    }

    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() { return errorCode; }

    public static BizException of(ErrorCode errorCode, String message) {
        return new BizException(errorCode, message);
    }
}
