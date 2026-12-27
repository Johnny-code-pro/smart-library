package com.library.servlet.admin;

import com.library.entity.Reader;
import com.library.service.ReaderManageService;
import com.library.service.impl.ReaderManageServiceImpl;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 读者列表（模块 D）：GET /admin/reader/list
 *
 * <p>支持关键字（证号/姓名/用户名/电话）与状态筛选 + 分页；
 * 列表另附每人的在借册数与未缴罚金，供管理员判断能否删除/冻结。</p>
 */
public class ReaderListServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 默认每页条数 */
    private static final int PAGE_SIZE = 10;

    private final ReaderManageService readerManageService = new ReaderManageServiceImpl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        String keyword = request.getParameter("keyword");
        Integer status = parseStatus(request.getParameter("status"));
        int pageNo = parseInt(request.getParameter("page"), 1);

        int total = readerManageService.count(keyword, status);
        int totalPages = total == 0 ? 1 : (total + PAGE_SIZE - 1) / PAGE_SIZE;
        // 页码双向兜底：手工改 URL 传 0 / 负数 / 超出末页都不该出现 "第 -3 页" 这种显示
        if (pageNo < 1) {
            pageNo = 1;
        }
        if (pageNo > totalPages) {
            pageNo = totalPages;
        }

        List<Reader> readers = readerManageService.findPage(keyword, status, pageNo, PAGE_SIZE);
        Map<Integer, Integer> borrowing = readerManageService.borrowingCounts(readers);
        Map<Integer, BigDecimal> unpaid = readerManageService.unpaidTotals(readers);
        List<ReaderRow> rows = new ArrayList<ReaderRow>();
        for (int i = 0; i < readers.size(); i++) {
            Reader reader = readers.get(i);
            Integer key = Integer.valueOf(reader.getReaderId());
            rows.add(new ReaderRow(reader, borrowing.get(key), unpaid.get(key)));
        }

        request.setAttribute("readerRows", rows);
        request.setAttribute("keyword", keyword == null ? "" : keyword.trim());
        request.setAttribute("status", status == null ? "" : String.valueOf(status));
        request.setAttribute("pageNo", Integer.valueOf(pageNo));
        request.setAttribute("totalPages", Integer.valueOf(totalPages));
        request.setAttribute("total", Integer.valueOf(total));

        request.getRequestDispatcher("/WEB-INF/views/admin/readerList.jsp").forward(request, response);
    }

    private static Integer parseStatus(String text) {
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
