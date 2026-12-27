package com.library.credit.controller;

import com.library.credit.service.BusinessException;
import com.library.entity.Reader;
import com.library.util.SessionKeys;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

/**
 * 解析当前登录读者。
 *
 * <p>信用与罚金数据属于读者私有数据，只接受 LoginFilter 放行后的登录 Session，
 * 不再回退到 reader01 等演示身份。</p>
 */
final class DemoIdentitySupport {

    private DemoIdentitySupport() {
    }

    static int resolveReaderId(HttpServletRequest request) throws BusinessException {
        HttpSession session = request.getSession(false);
        if (session == null) {
            throw new BusinessException("请先登录后再访问信用与罚金模块。");
        }

        Object loginReader = session.getAttribute(SessionKeys.LOGIN_READER);
        if (loginReader instanceof Reader) {
            int readerId = ((Reader) loginReader).getReaderId();
            if (readerId > 0) {
                return readerId;
            }
            throw new BusinessException("登录会话中的 readerId 无效。");
        }
        if (loginReader != null) {
            throw new BusinessException("登录会话中的 loginReader 类型无效。");
        }

        // 兼容尚未完成接入时可能存在的纯数字 Session 键。
        Object loginUserId = session.getAttribute("loginUserId");
        if (loginUserId instanceof Number) {
            int readerId = ((Number) loginUserId).intValue();
            if (readerId > 0) {
                return readerId;
            }
            throw new BusinessException("登录会话中的 loginUserId 无效。");
        }
        if (loginUserId != null) {
            throw new BusinessException("登录会话中的 loginUserId 类型无效。");
        }

        throw new BusinessException("请先登录后再访问信用与罚金模块。");
    }
}
