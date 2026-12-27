package com.library.servlet.admin;

import com.library.entity.OpLog;
import com.library.service.AdminManageService;
import com.library.service.OpLogQueryService;
import com.library.service.impl.AdminManageServiceImpl;
import com.library.service.impl.OpLogQueryServiceImpl;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 操作日志列表（模块 D）：GET /admin/oplog/list
 *
 * <p>支持按操作管理员、操作类型筛选与分页；DAO 已联表回填 adminName，
 * 页面直接写 ${log.adminName}。</p>
 */
public class OpLogListServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 日志默认每页条数，日志量比业务表大，多给一些 */
    private static final int PAGE_SIZE = 20;

    /** 管理员下拉框最多取多少个 */
    private static final int ADMIN_OPTION_LIMIT = 100;

    /** 操作类型中文标签：key 与数据库 op_type 一致，仅用于页面展示，筛选仍传英文码 */
    private static final Map<String, String> OP_TYPE_LABELS = new LinkedHashMap<String, String>();

    static {
        OP_TYPE_LABELS.put("BOOK_ADD", "新增图书");
        OP_TYPE_LABELS.put("BOOK_UPDATE", "修改图书");
        OP_TYPE_LABELS.put("BOOK_DELETE", "删除图书（移入回收站）");
        OP_TYPE_LABELS.put("BOOK_RESTORE", "撤销删除（恢复图书）");
        OP_TYPE_LABELS.put("BOOK_ON", "图书上架");
        OP_TYPE_LABELS.put("BOOK_OFF", "图书下架");
        OP_TYPE_LABELS.put("BOOK_COVER", "更新图书封面");
        OP_TYPE_LABELS.put("BOOK_STOCK_ADD", "增加馆藏册数");
        OP_TYPE_LABELS.put("BOOK_LOST", "登记图书遗失");
        OP_TYPE_LABELS.put("BOOK_DAMAGED", "登记图书报损");
        OP_TYPE_LABELS.put("READER_FREEZE", "冻结读者");
        OP_TYPE_LABELS.put("READER_UNFREEZE", "解冻读者");
        OP_TYPE_LABELS.put("READER_CREDIT", "调整读者信用分");
        OP_TYPE_LABELS.put("READER_DELETE", "删除读者");
        OP_TYPE_LABELS.put("ADMIN_ADD", "新增管理员");
        OP_TYPE_LABELS.put("ADMIN_UPDATE", "修改管理员资料");
        OP_TYPE_LABELS.put("ADMIN_ENABLE", "启用管理员");
        OP_TYPE_LABELS.put("ADMIN_DISABLE", "停用管理员");
        OP_TYPE_LABELS.put("ADMIN_RESET_PWD", "重置管理员密码");
        OP_TYPE_LABELS.put("ADMIN_DELETE", "删除管理员");
        OP_TYPE_LABELS.put("BORROW", "借书");
        OP_TYPE_LABELS.put("RETURN", "还书");
        OP_TYPE_LABELS.put("RENEW", "续借");
        OP_TYPE_LABELS.put("RESERVE", "预约图书");
        OP_TYPE_LABELS.put("RESERVE_CANCEL", "取消预约");
        OP_TYPE_LABELS.put("PENALTY_PAY", "缴纳罚金");
    }

    private final OpLogQueryService opLogQueryService = new OpLogQueryServiceImpl();
    private final AdminManageService adminManageService = new AdminManageServiceImpl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        Integer adminId = parseInteger(request.getParameter("adminId"));
        String opType = request.getParameter("opType");
        int pageNo = parseInt(request.getParameter("page"), 1);

        int total = opLogQueryService.count(adminId, opType);
        int totalPages = total == 0 ? 1 : (total + PAGE_SIZE - 1) / PAGE_SIZE;
        // 页码双向兜底，避免手工改 URL 出现负数页码
        if (pageNo < 1) {
            pageNo = 1;
        }
        if (pageNo > totalPages) {
            pageNo = totalPages;
        }

        List<OpLog> logs = opLogQueryService.findPage(adminId, opType, pageNo, PAGE_SIZE);
        List<OpLogRow> rows = new ArrayList<OpLogRow>();
        for (int i = 0; i < logs.size(); i++) {
            rows.add(new OpLogRow(logs.get(i)));
        }

        request.setAttribute("logRows", rows);
        request.setAttribute("admins", adminManageService.findPage(null, null, null, 1, ADMIN_OPTION_LIMIT));
        request.setAttribute("opTypes", opLogQueryService.opTypeOptions());
        request.setAttribute("opTypeLabels", OP_TYPE_LABELS);
        request.setAttribute("adminId", adminId == null ? "" : String.valueOf(adminId));
        request.setAttribute("opType", opType == null ? "" : opType.trim());
        request.setAttribute("pageNo", Integer.valueOf(pageNo));
        request.setAttribute("totalPages", Integer.valueOf(totalPages));
        request.setAttribute("total", Integer.valueOf(total));

        request.getRequestDispatcher("/WEB-INF/views/admin/opLogList.jsp").forward(request, response);
    }

    private static Integer parseInteger(String text) {
        if (text == null || text.trim().length() == 0) {
            return null;
        }
        try {
            return Integer.valueOf(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int parseInt(String text, int defaultValue) {
        if (text == null || text.trim().length() == 0) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
