package com.example.common;

import lombok.Getter;

/**
 * 业务异常（全局异常处理器捕获）
 * 带 code 字段，便于全局异常处理器返回统一错误码
 */
@Getter
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(String message) {
        super(message);
        this.code = 400;
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }
}
