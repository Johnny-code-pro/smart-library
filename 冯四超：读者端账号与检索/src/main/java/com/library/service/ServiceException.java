package com.library.service;

/**
 * 业务层异常。
 *
 * <p>Service 校验不通过时抛出本异常，message 是可以直接显示给用户的中文提示。
 * Servlet 捕获后把 message 放进 request 的 {@code SessionKeys.ERROR_MESSAGE}，
 * 由 JSP 读取并渲染，避免在 Servlet 里拼页面文字。</p>
 */
public class ServiceException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * 构造业务异常。
     *
     * @param message 面向用户的中文提示
     */
    public ServiceException(String message) {
        super(message);
    }
}
