package com.library.exception;

/**
 * 业务异常：Service 层校验不通过时抛出，message 为可直接展示给用户的中文提示。
 *
 * <p>继承 RuntimeException，不强制调用方 catch；Servlet 捕获后转成页面提示，
 * 不捕获则落到 500 页。</p>
 */
public class BizException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * @param message 面向用户的中文提示
     */
    public BizException(String message) {
        super(message);
    }

    /**
     * @param message 面向用户的中文提示
     * @param cause   底层原因
     */
    public BizException(String message, Throwable cause) {
        super(message, cause);
    }
}