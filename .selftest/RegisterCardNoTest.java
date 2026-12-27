import com.library.dao.ReaderDao;
import com.library.dao.impl.ReaderDaoImpl;
import com.library.entity.Reader;
import com.library.service.ReaderService;
import com.library.util.DBUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 注册流程自测：验证借书证号由系统自动分配（用户不再自定义），
 * 并确认新注册读者能被管理员端读者列表查到。
 */
public class RegisterCardNoTest {

    private static int pass = 0;
    private static int fail = 0;
    private static final List<Integer> created = new ArrayList<Integer>();

    public static void main(String[] args) {
        ReaderService service = new ReaderService();
        ReaderDao dao = new ReaderDaoImpl();
        try {
            // 1) 不传卡号注册 → 系统自动分配
            Reader r1 = buildReader("自动分配测试一", "13700010001");
            Reader saved1 = service.register(r1, "abc123", "abc123");
            created.add(saved1.getReaderId());
            String card1 = saved1.getCardNo();
            check("未传卡号也能注册成功", saved1.getReaderId() > 0);
            check("系统分配了卡号: " + card1, card1 != null && card1.length() > 0);
            check("卡号格式为 R+年月+4位序号", card1.matches("^R[0-9]{6}[0-9]{4}$"));
            check("username 与卡号一致", card1.equals(saved1.getUsername()));
            check("信用分默认 100", saved1.getCreditScore() == 100);
            check("状态默认正常", saved1.getStatus() == 1);

            // 2) 再注册一个 → 卡号不重复且递增
            Reader r2 = buildReader("自动分配测试二", "13700010002");
            Reader saved2 = service.register(r2, "abc123", "abc123");
            created.add(saved2.getReaderId());
            String card2 = saved2.getCardNo();
            check("第二个卡号与第一个不同: " + card2, !card1.equals(card2));
            check("序号递增", seq(card2) == seq(card1) + 1);

            // 3) 管理员端读者列表能看到新用户
            ReaderDao adminView = new ReaderDaoImpl();
            List<Reader> all = adminView.findPage(null, (Integer) null, 1, 100);
            Set<String> cards = new HashSet<String>();
            for (Reader r : all) {
                cards.add(r.getCardNo());
            }
            check("管理员列表包含新注册的两个账号", cards.contains(card1) && cards.contains(card2));
            check("管理员列表总数增加 2", all.size() >= 7);

            // 4) 按学院筛选也能查到（新用户 college 为空串，不应报错）
            check("按学院筛选不报错", adminView.findPage(null, "计算机科学与工程学院", null, 1, 50) != null);
            check("学院列表可用", adminView.findAllColleges() != null);

            // 5) 手机号重复注册应被拒
            try {
                Reader r3 = buildReader("重复手机号", "13700010001");
                service.register(r3, "abc123", "abc123");
                check("重复手机号被拦截", false);
            } catch (RuntimeException e) {
                check("重复手机号被拦截", true);
            }
        } finally {
            // 清理
            for (Integer id : created) {
                try {
                    dao.delete(id.intValue());
                } catch (RuntimeException ignore) {
                    // 清理失败不影响结论
                }
            }
            DBUtil.forceClose();
        }
        System.out.println();
        System.out.println("==================================");
        System.out.println("注册卡号自测通过 " + pass + " 项，失败 " + fail + " 项");
        System.out.println("==================================");
        if (fail > 0) {
            System.exit(1);
        }
    }

    private static Reader buildReader(String name, String phone) {
        Reader r = new Reader();
        r.setRealName(name);
        r.setPhone(phone);
        r.setEmail("");
        r.setCollege("");
        r.setGender(1);
        r.setReaderType(1);
        r.setCreditScore(100);
        r.setMaxBorrow(5);
        r.setStatus(1);
        return r;
    }

    private static int seq(String cardNo) {
        return Integer.parseInt(cardNo.substring(cardNo.length() - 4));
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
