package com.library.service;

import java.io.Serializable;

/**
 * 业务方法统一返回值。
 *
 * <p>设计约定：Service 的写操作方法一律返回 BizResult，<b>不向外抛异常</b>，
 * 失败原因用中文 message 描述，便于 JSP 直接显示，避免 Tomcat 500 页面。
 * code 供前端/联调判断分支，例如 INSUFFICIENT_QUOTA、BOOK_RESERVED。</p>
 *
 * <p>本类是各组共用的轻量结果对象，不是 entity 实体，不与数据库表对应。</p>
 */
public class BizResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean success;
    private String code;
    private String message;
    private Object data;

    public BizResult() {
    }

    private BizResult(boolean success, String code, String message, Object data) {
        this.success = success;
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static BizResult ok(String message) {
        return new BizResult(true, "OK", message, null);
    }

    public static BizResult ok(String message, Object data) {
        return new BizResult(true, "OK", message, data);
    }

    public static BizResult fail(String code, String message) {
        return new BizResult(false, code, message, null);
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Object getData() {
        return data;
    }

    public void setData(Object data) {
        this.data = data;
    }
}
