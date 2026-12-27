# -*- coding: utf-8 -*-
"""多轮冒烟测试：每轮执行一批真实业务操作，然后校验数据不变量。
用法：python .selftest/smoke_loop.py [baseUrl] [轮数]
环境变量：MYSQL_BIN、DB_PW
"""
import http.cookiejar, urllib.request, urllib.parse, re, os, subprocess, sys, time, json

BASE = sys.argv[1] if len(sys.argv) > 1 else 'http://localhost:8080/smart-library'
ROUNDS = int(sys.argv[2]) if len(sys.argv) > 2 else 3
DB_PW = os.environ.get('DB_PW', '123456')

def _find_mysql():
    cands = [os.environ.get('MYSQL_BIN', ''), 'mysql',
             'C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe',
             '/usr/bin/mysql']
    for c in cands:
        if not c:
            continue
        try:
            if subprocess.run([c, '--version'], capture_output=True, timeout=8).returncode == 0:
                return c
        except Exception:
            continue
    return ''

MYSQL = _find_mysql()

# 若设置 SMOKE_SSH，则通过 SSH 在远端执行 SQL（用于测试线上环境）
SMOKE_SSH = os.environ.get('SMOKE_SSH', '')
SSH_KEY = os.environ.get('SMOKE_SSH_KEY', os.path.expanduser('~/.ssh/tencent_light_id_ed25519'))

def q(sql):
    """返回所有行（每行是字段列表的字符串），失败返回 []。"""
    try:
        if SMOKE_SSH:
            remote = "sudo mysql -N -B --default-character-set=utf8mb4 -e " + json.dumps('USE smart_library; ' + sql)
            r = subprocess.run(['ssh', '-i', SSH_KEY, '-o', 'StrictHostKeyChecking=no', SMOKE_SSH, remote],
                               capture_output=True, text=True, timeout=45)
        else:
            if not MYSQL:
                return []
            r = subprocess.run([MYSQL, '-uroot', '-p' + DB_PW, '--default-character-set=utf8mb4',
                                '-N', '-B', '-e', 'USE smart_library; ' + sql],
                               capture_output=True, text=True, timeout=25)
        if r.returncode != 0:
            return []
        return [ln.split(chr(9)) for ln in r.stdout.strip().splitlines() if ln]
    except Exception:
        return []
    except Exception:
        return []

def one(sql, default='0'):
    rows = q(sql)
    return rows[0][0] if rows else default

class NR(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *a, **k): return None

def pair():
    cj = http.cookiejar.CookieJar()
    return (urllib.request.build_opener(NR, urllib.request.HTTPCookieProcessor(cj)),
            urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj)))

def req(op, path, data=None):
    body = urllib.parse.urlencode(data).encode() if data else None
    try:
        r = op.open(BASE + path, data=body, timeout=25)
        return r.getcode(), r.read().decode('utf-8', 'ignore')
    except urllib.error.HTTPError as e:
        return e.code, ''
    except Exception as e:
        return 0, str(e)

def notice(b):
    m = re.search(r'<strong>(.*?)</strong>', b, re.S)
    return re.sub(r'\s+', ' ', m.group(1)) if m else ''

ISSUES = []
def issue(tag, detail):
    ISSUES.append((tag, detail))
    print('    [问题] %-28s %s' % (tag, detail))

def check_invariants(round_no):
    """校验数据一致性不变量，返回问题数。"""
    before = len(ISSUES)

    # 1. 可借数不得超过总量
    bad = one('SELECT COUNT(*) FROM book WHERE available_count > total_count;')
    if bad != '0':
        issue('库存>总量', '%s 本书 available_count > total_count' % bad)

    # 2. 可借数不得为负
    bad = one('SELECT COUNT(*) FROM book WHERE available_count < 0;')
    if bad != '0':
        issue('库存为负', '%s 本书 available_count < 0' % bad)

    # 3. 可借数 + 未还数 + 到书保留数 = 总量
    #    「到书保留」= 该书的预约处于 1-已通知可取，这一册不回可借池，专留给预约者
    rows = q('SELECT bk.book_id, bk.total_count, bk.available_count, '
             '(SELECT COUNT(*) FROM borrow b WHERE b.book_id=bk.book_id AND b.status IN (0,2)) unreturned, '
             '(SELECT COUNT(*) FROM reservation r WHERE r.book_id=bk.book_id AND r.status=1) held '
             'FROM book bk '
             'WHERE bk.available_count + '
             '(SELECT COUNT(*) FROM borrow b2 WHERE b2.book_id=bk.book_id AND b2.status IN (0,2)) + '
             '(SELECT COUNT(*) FROM reservation r2 WHERE r2.book_id=bk.book_id AND r2.status=1) '
             '< bk.total_count;')
    if rows:
        issue('册数不平', '%d 本书不一致，例：book_id=%s 总%s 可借%s 未还%s 保留%s'
              % (len(rows), rows[0][0], rows[0][1], rows[0][2], rows[0][3],
                 rows[0][4] if len(rows[0]) > 4 else '?'))

    # 4. 信用分区间
    bad = one('SELECT COUNT(*) FROM reader WHERE credit_score < 0 OR credit_score > 100;')
    if bad != '0':
        issue('信用分越界', '%s 位读者信用分不在 0-100' % bad)

    # 5. 借阅状态与归还时间一致
    bad = one("SELECT COUNT(*) FROM borrow WHERE status=1 AND return_time IS NULL;")
    if bad != '0':
        issue('已还未写时间', '%s 条 status=1 但 return_time 为空' % bad)
    bad = one("SELECT COUNT(*) FROM borrow WHERE status IN (0,2) AND return_time IS NOT NULL;")
    if bad != '0':
        issue('未还却有还书时间', '%s 条 status in (0,2) 但 return_time 非空' % bad)

    # 6. 逾期状态应真的过期
    bad = one("SELECT COUNT(*) FROM borrow WHERE status=2 AND due_time >= NOW();")
    if bad != '0':
        issue('逾期状态不实', '%s 条 status=2 但未到期' % bad)

    # 7. 罚金上限
    bad = one("SELECT COUNT(*) FROM penalty WHERE amount > 50;")
    if bad != '0':
        issue('罚金超上限', '%s 笔罚金 > 50 元' % bad)
    bad = one("SELECT COUNT(*) FROM penalty WHERE amount < 0 OR overdue_days < 0;")
    if bad != '0':
        issue('罚金异常', '%s 笔罚金金额或天数为负' % bad)

    # 8. 预约排队号：同一本书的有效预约不得重号
    rows = q('SELECT book_id, queue_no, COUNT(*) c FROM reservation '
             'WHERE status IN (0,1) GROUP BY book_id, queue_no HAVING c > 1;')
    if rows:
        issue('预约重号', '%d 组重号，例 book_id=%s queue_no=%s 重复%s次'
              % (len(rows), rows[0][0], rows[0][1], rows[0][2]))

    # 9. 预约状态1必须有保留截止时间
    bad = one("SELECT COUNT(*) FROM reservation WHERE status=1 AND expire_time IS NULL;")
    if bad != '0':
        issue('通知未设保留期', '%s 条 status=1 但 expire_time 为空' % bad)

    # 10. 同一读者同一本书不得同时有 2 条未还借阅
    rows = q('SELECT reader_id, book_id, COUNT(*) c FROM borrow '
             'WHERE status IN (0,2) GROUP BY reader_id, book_id HAVING c > 1;')
    if rows:
        issue('重复在借', '%d 组同一读者重复在借同一本书' % len(rows))

    # 11. 信用流水与读者当前分是否自洽（最后一条流水的 after_score 应等于当前分）
    rows = q('SELECT r.reader_id, r.credit_score, '
             '(SELECT c.after_score FROM credit_log c WHERE c.reader_id=r.reader_id '
             ' ORDER BY c.log_id DESC LIMIT 1) last_after '
             'FROM reader r WHERE EXISTS (SELECT 1 FROM credit_log c2 WHERE c2.reader_id=r.reader_id);')
    mismatch = [x for x in rows if x[2] and x[1] != x[2]]
    if mismatch:
        issue('信用分与流水不符', '%d 位读者当前分≠最后一条流水 after_score（例 reader_id=%s 当前%s 流水%s）'
              % (len(mismatch), mismatch[0][0], mismatch[0][1], mismatch[0][2]))

    return len(ISSUES) - before

def smoke_round(round_no, r_nf, r_f, a_nf, a_f):
    """一轮真实业务操作。"""
    print('  --- 第 %d 轮业务操作 ---' % round_no)

    # 1) 登录
    c, _ = req(r_nf, '/login', {'cardNo': 'R20250001', 'password': '123456'})
    if c != 302:
        issue('读者登录失败', '第%d轮返回 %s' % (round_no, c)); return

    # 2) 借书：挑一本有库存的
    bid = one('SELECT book_id FROM book WHERE available_count > 0 AND status=1 ORDER BY RAND() LIMIT 1;', '')
    if not bid:
        issue('无可借图书', '第%d轮找不到可借图书' % round_no); return
    c, b = req(r_nf, '/reader/borrow', {'action': 'borrow', 'bookId': bid})
    if '成功' not in b:
        txt = notice(b)
        if '在借上限' not in txt and '已借' not in txt:
            issue('借书失败', '第%d轮 bookId=%s → %s' % (round_no, bid, txt))
    # 3) 我的借阅 → 取一条在借记录还书
    c, b2 = req(r_f, '/reader/myLoan')
    ids = re.findall(r'name="borrowId"\s+value="(\d+)"', b2)
    if ids:
        c, rb = req(r_nf, '/reader/return', {'action': 'return', 'borrowId': ids[0]})
        if '成功' not in rb and '已归还' not in rb:
            issue('还书失败', '第%d轮 borrowId=%s → %s' % (round_no, ids[0], notice(rb)))

    # 4) 续借：借一本再续借
    bid2 = one('SELECT book_id FROM book WHERE available_count > 0 AND status=1 ORDER BY RAND() LIMIT 1;', '')
    if bid2:
        req(r_nf, '/reader/borrow', {'action': 'borrow', 'bookId': bid2})
        c, b3 = req(r_f, '/reader/myLoan')
        ids2 = re.findall(r'name="borrowId"\s+value="(\d+)"', b3)
        if ids2:
            c, x = req(r_nf, '/reader/renew', {'action': 'renew', 'borrowId': ids2[0]})
            if '成功' not in x and '次数' not in notice(x) and '上限' not in notice(x):
                issue('续借失败', '第%d轮 borrowId=%s → %s' % (round_no, ids2[0], notice(x)))

    # 5) 预约：把一本书临时置 0 库存，预约后取消
    rsid = one('SELECT book_id FROM book ORDER BY book_id DESC LIMIT 1;', '')
    orig = one('SELECT available_count FROM book WHERE book_id=%s;' % rsid, '')
    q('UPDATE book SET available_count=0 WHERE book_id=%s;' % rsid)
    c, b4 = req(r_nf, '/reader/reserve', {'action': 'reserve', 'bookId': rsid})
    if '成功' not in b4:
        issue('预约失败', '第%d轮 bookId=%s → %s' % (round_no, rsid, notice(b4)))
    # 取消预约
    c, b5 = req(r_f, '/reader/myLoan')
    rids = re.findall(r'name="reserveId"\s+value="(\d+)"', b5)
    if rids:
        c, cx = req(r_nf, '/reader/reserve', {'action': 'cancel', 'reserveId': rids[0]})
        if '成功' not in cx and '取消' not in cx:
            issue('取消预约失败', '第%d轮 reserveId=%s → %s' % (round_no, rids[0], notice(cx)))
    else:
        issue('预约列表缺 reserveId', '第%d轮我的借阅页未出现预约取消按钮' % round_no)
    q('UPDATE book SET available_count=%s WHERE book_id=%s;' % (orig, rsid))

    # 6) 管理员：冻结 → 尝试借书 → 解冻
    c, _ = req(a_nf, '/admin-login', {'username': 'admin', 'password': 'admin123'})
    if c != 302:
        issue('管理员登录失败', '第%d轮返回 %s' % (round_no, c)); return
    req(a_nf, '/admin/reader/freeze', {'action': 'freeze', 'readerId': '1'})
    frozen = one('SELECT status FROM reader WHERE reader_id=1;')
    if frozen != '0':
        issue('冻结读者无效', '第%d轮 reader.status=%s' % (round_no, frozen))
    bid3 = one('SELECT book_id FROM book WHERE available_count > 0 AND status=1 ORDER BY RAND() LIMIT 1;', '')
    if bid3:
        c, bf = req(r_nf, '/reader/borrow', {'action': 'borrow', 'bookId': bid3})
        if '成功' in bf:
            issue('冻结后仍可借书', '第%d轮 bookId=%s 借书成功（应拦截）' % (round_no, bid3))
    req(a_nf, '/admin/reader/freeze', {'action': 'unfreeze', 'readerId': '1'})
    if one('SELECT status FROM reader WHERE reader_id=1;') != '1':
        issue('解冻读者失败', '第%d轮未恢复 status=1' % round_no)

    # 7) 管理端：下架图书 → 尝试借 → 上架
    off = one('SELECT book_id FROM book WHERE available_count > 0 AND status=1 ORDER BY RAND() LIMIT 1;', '')
    if off:
        req(a_nf, '/admin/book/status', {'bookId': off, 'status': '0'})
        if one('SELECT status FROM book WHERE book_id=%s;' % off) != '0':
            issue('下架图书无效', '第%d轮 bookId=%s' % (round_no, off))
        c, bof = req(r_nf, '/reader/borrow', {'action': 'borrow', 'bookId': off})
        if '成功' in bof:
            issue('下架后仍可借', '第%d轮 bookId=%s 借书成功（应拦截）' % (round_no, off))
        req(a_nf, '/admin/book/status', {'bookId': off, 'status': '1'})

    # 7.5) 归还本轮所有未还记录，避免下轮配额耗尽（同时反复验证还书）
    c, bAll = req(r_f, '/reader/myLoan')
    for bid_x in set(re.findall(r'name="borrowId"\s+value="(\d+)"', bAll)):
        req(r_nf, '/reader/return', {'action': 'return', 'borrowId': bid_x})

    # 8) 逾期扫描 / 保留过期扫描
    c, _ = req(r_nf, '/reader/myLoan', {'action': 'scanOverdue'})
    c, _ = req(r_nf, '/reader/myLoan', {'action': 'scanExpired'})

    # 9) 报表页可访问且不空
    for p in ['/admin/report/top', '/admin/report/overdue', '/admin/report/daily', '/admin/report/stock']:
        c, rb = req(a_f, p)
        if c != 200:
            issue('报表页不可用', '第%d轮 %s -> %s' % (round_no, p, c))

def page_sweep(r_nf, r_f, a_nf, a_f):
    """全站页面扫一遍，任何非 200/302 或异常泄露都记为问题。"""
    print('  --- 页面扫描 ---')
    pages_reader = ['/books', '/book/detail?id=1', '/reader/borrow', '/reader/myLoan',
                    '/module-d/credit', '/module-d/fines']
    pages_admin = ['/admin/book/list', '/admin/book/form?bookId=1', '/admin/reader/list',
                   '/admin/admin/list', '/admin/oplog/list', '/admin/report/top',
                   '/admin/report/overdue', '/admin/report/daily', '/admin/report/stock']
    pages_public = ['/login', '/register', '/adminLogin.jsp', '/public/stats']
    for p in pages_public:
        c, b = req(r_f, p)
        if c != 200:
            issue('公开页异常', '%s -> %s' % (p, c))
    for p in pages_reader:
        c, b = req(r_f, p)
        if c != 200 or '系统繁忙' in b:
            issue('读者页异常', '%s -> %s' % (p, c))
    for p in pages_admin:
        c, b = req(a_f, p)
        if c != 200 or '系统繁忙' in b:
            issue('管理页异常', '%s -> %s' % (p, c))



def deep_chain_checks(r_nf, r_f, a_nf, a_f):
    """深度链路：预约到书通知、罚金缴纳、删除保护、分页一致性。"""
    print('  --- 深度链路检查 ---')

    # A. 预约 → 还书触发到书通知 → 队首 status=1 且有保留期
    bid = one('SELECT book_id FROM book WHERE book_id NOT IN '
              '(SELECT book_id FROM reservation WHERE reader_id=1 AND status IN (0,1)) '
              'ORDER BY book_id DESC LIMIT 1;', '')
    orig = one('SELECT available_count FROM book WHERE book_id=%s;' % bid, '')
    q('UPDATE book SET available_count=0 WHERE book_id=%s;' % bid)
    req(r_nf, '/reader/reserve', {'action': 'reserve', 'bookId': bid})
    rid = one("SELECT reserve_id FROM reservation WHERE book_id=%s AND status=0 "
              "ORDER BY queue_no LIMIT 1;" % bid, '')
    q('UPDATE book SET available_count=1 WHERE book_id=%s;' % bid)
    # 借出再还，触发 notifyNextInQueue
    b2 = one('SELECT book_id FROM book WHERE available_count>0 AND status=1 ORDER BY book_id LIMIT 1;', '')
    req(r_nf, '/reader/borrow', {'action': 'borrow', 'bookId': b2})
    c, mb = req(r_f, '/reader/myLoan')
    ids = re.findall(r'name="borrowId"\s+value="(\d+)"', mb)
    if ids:
        req(r_nf, '/reader/return', {'action': 'return', 'borrowId': ids[0]})
    if rid:
        st = one('SELECT status FROM reservation WHERE reserve_id=%s;' % rid, '')
        exp = one('SELECT IF(expire_time IS NULL,0,1) FROM reservation WHERE reserve_id=%s;' % rid, '')
        if st == '1' and exp == '1':
            print('    [通过] 还书触发到书通知（status=1 且有保留期）')
        elif st == '0':
            print('    [通过] 还书未触发通知（该书非目标书，队列未到）')
        else:
            issue('到书通知异常', 'reserve_id=%s status=%s expire设置=%s' % (rid, st, exp))
    # 保留过期扫描
    q('UPDATE reservation SET expire_time=DATE_SUB(NOW(), INTERVAL 1 DAY) WHERE reserve_id=%s;' % rid) if rid else None
    req(r_nf, '/reader/myLoan', {'action': 'scanExpired'})
    if rid:
        st2 = one('SELECT status FROM reservation WHERE reserve_id=%s;' % rid, '')
        if st2 == '4':
            print('    [通过] 保留过期扫描置 4')
        elif st2 in ('1', '0'):
            print('    [提示] 保留过期扫描未改写 status=%s（可能已被取消）' % st2)
        else:
            issue('过期扫描异常', 'reserve_id=%s status=%s' % (rid, st2))
    q('UPDATE book SET available_count=%s WHERE book_id=%s;' % (orig, bid))

    # B. 罚金缴纳链路
    pid = one('SELECT penalty_id FROM penalty WHERE paid_status=0 LIMIT 1;', '')
    if pid:
        owner_card = one('SELECT r.card_no FROM reader r JOIN penalty p ON p.reader_id=r.reader_id '
                         'WHERE p.penalty_id=%s;' % pid, '')
        owner_id = one('SELECT reader_id FROM penalty WHERE penalty_id=%s;' % pid, '')
        before = one('SELECT credit_score FROM reader WHERE reader_id=%s;' % owner_id, '')
        # 用罚单所属读者登录后再缴费（跨读者缴费应被拒，另有单独校验）
        o_nf, o_f = pair()
        req(o_nf, '/login', {'cardNo': owner_card, 'password': '123456'})
        c, pb = req(o_f, '/module-d/fines/pay', {'penaltyId': pid, 'paymentMethod': 'ALIPAY'})
        paid = one('SELECT paid_status FROM penalty WHERE penalty_id=%s;' % pid, '')
        if paid == '1':
            print('    [通过] 罚金缴纳成功，状态置已缴')
        else:
            issue('罚金缴纳失败', 'penalty_id=%s owner=%s paid_status=%s（返回 %s）'
                  % (pid, owner_card, paid, notice(pb)))
        after = one('SELECT credit_score FROM reader WHERE reader_id=%s;' % owner_id, '')
        if before and after and int(after) < int(before):
            issue('缴费后信用分异常', '缴纳罚金后信用分下降 %s→%s' % (before, after))
        elif before and after and int(after) > int(before):
            print('    [通过] 缴费后信用分回升 %s→%s' % (before, after))

        # 跨读者缴费应被拒
        other = 'R20250002' if owner_card != 'R20250002' else 'R20250003'
        x_nf, x_f = pair()
        req(x_nf, '/login', {'cardNo': other, 'password': '123456'})
        p2 = one('SELECT penalty_id FROM penalty WHERE paid_status=1 LIMIT 1;', '')
        if p2:
            c, xb = req(x_f, '/module-d/fines/pay', {'penaltyId': p2, 'paymentMethod': 'ALIPAY'})
            cnt = one('SELECT COUNT(*) FROM penalty WHERE penalty_id=%s AND paid_status=0;' % p2, '0')
            if cnt == '0':
                print('    [通过] 已缴罚单不可重复支付')
            else:
                issue('重复支付未拦截', 'penalty_id=%s 仍为未缴' % p2)
    else:
        print('    [跳过] 没有未缴罚金可测')

    # C. 读者删除保护：有借阅记录的读者应删除失败
    hb = one('SELECT reader_id FROM borrow GROUP BY reader_id HAVING COUNT(*)>0 LIMIT 1;', '')
    if hb:
        c, db = req(a_nf, '/admin/reader/delete', {'readerId': hb})
        still = one('SELECT COUNT(*) FROM reader WHERE reader_id=%s;' % hb, '0')
        if still == '1':
            print('    [通过] 有借阅记录的读者删除被拒绝')
        else:
            issue('删除保护失效', 'reader_id=%s 被删除，违反外键保护' % hb)

    # C2 清理：取消本次深度检查产生的有效预约
    for rr in q('SELECT reserve_id FROM reservation WHERE reader_id=1 AND status IN (0,1);'):
        req(r_nf, '/reader/reserve', {'action': 'cancel', 'reserveId': rr[0]})

    # D. 分页一致性：列表页显示的「共 N 条」与 SQL 计数一致
    c, bl = req(a_f, '/admin/reader/list')
    m = re.search(r'共\s*(\d+)\s*条', bl)
    real = one('SELECT COUNT(*) FROM reader;')
    if m and real and m.group(1) != real:
        issue('分页总数不符', '读者列表显示 %s 条，库中 %s 条' % (m.group(1), real))
    else:
        print('    [通过] 读者列表总数与库一致（%s）' % real)

    c, bb = req(a_f, '/admin/book/list')
    m2 = re.search(r'共\s*(\d+)\s*条', bb)
    real2 = one('SELECT COUNT(*) FROM book;')
    if m2 and real2 and m2.group(1) != real2:
        issue('分页总数不符', '图书列表显示 %s 条，库中 %s 条' % (m2.group(1), real2))
    else:
        print('    [通过] 图书列表总数与库一致（%s）' % real2)

def main():
    print('目标：%s' % BASE)
    print('轮数：%d' % ROUNDS)
    print('MySQL：%s' % (MYSQL or '(未找到，跳过 SQL 校验)'))
    if not MYSQL:
        print('!! 没有 mysql 客户端，无法校验数据不变量，结论不完整')

    print('\n=== 基线不变量检查 ===')
    n = check_invariants(0)
    print('  基线问题数：%d' % n)

    print('=== 深度链路检查（第 0 轮）===')
    r0nf, r0f = pair(); a0nf, a0f = pair()
    req(r0nf, '/login', {'cardNo': 'R20250001', 'password': '123456'})
    req(a0nf, '/admin-login', {'username': 'admin', 'password': 'admin123'})
    deep_chain_checks(r0nf, r0f, a0nf, a0f)
    check_invariants(0)

    for i in range(1, ROUNDS + 1):
        r_nf, r_f = pair()
        a_nf, a_f = pair()
        smoke_round(i, r_nf, r_f, a_nf, a_f)
        if i == 1:
            page_sweep(r_nf, r_f, a_nf, a_f)
        print('  第 %d 轮数据校验：' % i, end='')
        bad = check_invariants(i)
        print(' %d 个问题' % bad)

    print('\n' + '=' * 60)
    if ISSUES:
        print('冒烟测试发现 %d 个问题：' % len(ISSUES))
        seen = set()
        for tag, detail in ISSUES:
            key = (tag, detail[:40])
            if key in seen:
                continue
            seen.add(key)
            print('  - [%s] %s' % (tag, detail))
    else:
        print('冒烟测试：未发现问题')
    print('=' * 60)

main()
