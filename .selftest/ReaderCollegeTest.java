import com.library.dao.ReaderDao;
import com.library.dao.impl.ReaderDaoImpl;
import com.library.entity.Reader;
import com.library.util.DBUtil;

import java.util.List;

/** V2 迁移自测：验证 reader.college 的读写与按学院查询。 */
public class ReaderCollegeTest {

    private static int pass = 0;
    private static int fail = 0;

    public static void main(String[] args) {
        ReaderDao dao = new ReaderDaoImpl();
        try {
            // 1) 读取
            Reader r1 = dao.findByCardNo("R20250001");
            check("读取 college 非空", r1 != null && r1.getCollege() != null && r1.getCollege().length() > 0);
            check("college 值正确", r1 != null && "计算机科学与工程学院".equals(r1.getCollege()));

            // 2) 按学院筛选
            List<Reader> cs = dao.findPage(null, "计算机科学与工程学院", null, 1, 20);
            check("按学院筛选返回 2 条", cs.size() == 2);
            check("筛选结果学院一致", cs.size() == 2 && "计算机科学与工程学院".equals(cs.get(0).getCollege()));

            // 3) 学院 + 关键字组合
            List<Reader> combo = dao.findPage("王小明", "计算机科学与工程学院", null, 1, 20);
            check("学院+姓名组合返回 1 条", combo.size() == 1);

            // 4) 学院 + 状态组合
            List<Reader> normal = dao.findPage(null, null, Integer.valueOf(1), 1, 20);
            check("按状态=正常筛选可用", normal.size() >= 4);
            List<Reader> frozen = dao.findPage(null, null, Integer.valueOf(0), 1, 20);
            check("按状态=冻结筛选可用（reader05 已冻结）", frozen.size() == 1);

            // 5) 学院列表
            List<String> colleges = dao.findAllColleges();
            check("学院列表 = 4 个", colleges.size() == 4);
            check("学院列表不含空串", !colleges.contains(""));

            // 6) count 重载
            check("count(学院) = 2", dao.count(null, "计算机科学与工程学院", null) == 2);
            check("count(全条件 null) = 5", dao.count(null, null, null) == 5);

            // 7) 旧签名仍可用（兼容成员 E 现有代码）
            check("旧 findPage(keyword,status) 可用", dao.findPage(null, null, 1, 10).size() == 5);
            check("旧 count(keyword,status) 可用", dao.count(null, null) == 5);

            // 8) 写入：新增带学院的读者
            Reader tmp = new Reader();
            tmp.setCardNo("TMPC001");
            tmp.setUsername("tmpcollege");
            tmp.setPassword("e10adc3949ba59abbe56e057f20f883e");
            tmp.setRealName("学院测试");
            tmp.setCollege("测试学院");
            tmp.setGender(1);
            tmp.setPhone("13600009999");
            tmp.setEmail("t@lib.edu.cn");
            tmp.setReaderType(1);
            tmp.setCreditScore(100);
            tmp.setMaxBorrow(5);
            tmp.setStatus(1);
            check("insert 成功", dao.insert(tmp) == 1);
            Reader back = dao.findByCardNo("TMPC001");
            check("insert 后 college 正确", back != null && "测试学院".equals(back.getCollege()));

            // 9) 更新学院
            back.setCollege("改名学院");
            check("update 成功", dao.update(back) == 1);
            check("update 后 college 已变", "改名学院".equals(dao.findByCardNo("TMPC001").getCollege()));

            // 10) 清理
            check("delete 成功", dao.delete(back.getReaderId()) == 1);
            check("delete 后查不到", dao.findByCardNo("TMPC001") == null);
            check("学院列表恢复 4 个", dao.findAllColleges().size() == 4);
        } finally {
            DBUtil.forceClose();
        }
        System.out.println();
        System.out.println("==================================");
        System.out.println("学院字段自测通过 " + pass + " 项，失败 " + fail + " 项");
        System.out.println("==================================");
        if (fail > 0) {
            System.exit(1);
        }
    }

    private static void check(String desc, boolean ok) {
        if (ok) {
            pass++;
            System.out.println("[PASS] " + desc);
        } else {
            fail++;
            System.out.println("[FAIL] " + desc);
        }
    }
}
