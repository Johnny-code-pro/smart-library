# -*- coding: utf-8 -*-
"""业务规则回归：借书 5 校验、还书、续借、预约、权限。
   书号从数据库动态挑选，测试结束自动清理，可与演示数据共存。
   环境变量：MYSQL_BIN（mysql 可执行文件路径）、DB_PW（root 密码，默认 123456）。
"""
import http.cookiejar, urllib.request, urllib.parse, re, os, subprocess

BASE = "http://localhost:8080/smart-library"
def _find_mysql():
    """按优先级查找 mysql 客户端：环境变量 > PATH > Windows 常见安装路径。"""
    cands = [os.environ.get('MYSQL_BIN', ''), 'mysql', 'mysql.exe',
             'C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe',
             'C:/Program Files/MySQL/MySQL Server 8.4/bin/mysql.exe',
             '/usr/bin/mysql']
    for c in cands:
        if not c:
            continue
        try:
            r = subprocess.run([c, '--version'], capture_output=True, timeout=8)
            if r.returncode == 0:
                return c
        except Exception:
            continue
    return ''

MYSQL = _find_mysql()
DB_PW = os.environ.get('DB_PW', '123456')

P = F = 0
def ok(m):
    global P; P += 1; print('  [OK]  ' + m)
def bad(m):
    global F; F += 1; print('  [FAIL] ' + m)

def db_query(sql):
    """执行一条 SQL，返回首行首列；失败返回空串。"""
    try:
        out = subprocess.run([MYSQL, '-uroot', '-p' + DB_PW, '--default-character-set=utf8mb4',
                              '-N', '-B', '-e', 'USE smart_library; ' + sql],
                             capture_output=True, text=True, timeout=20)
        if out.returncode != 0:
            return ''
        lines = out.stdout.strip().splitlines()
        return lines[0].strip() if lines else ''
    except Exception:
        return ''

# 无库存场景用的书与其原始可借数（测试结束精确还原，不污染数据）
NO_STOCK_BOOK = ''
NO_STOCK_ORIGINAL = ''

def pick_books():
    """有库存的书取库里第一本；无库存的书临时制造（置 0），保证场景确定。"""
    global NO_STOCK_BOOK, NO_STOCK_ORIGINAL
    a = db_query('SELECT book_id FROM book WHERE available_count > 0 ORDER BY book_id LIMIT 1;')
    NO_STOCK_BOOK = db_query('SELECT book_id FROM book ORDER BY book_id DESC LIMIT 1;')
    if NO_STOCK_BOOK:
        NO_STOCK_ORIGINAL = db_query('SELECT available_count FROM book WHERE book_id = %s;' % NO_STOCK_BOOK)
        db_query('UPDATE book SET available_count = 0 WHERE book_id = %s;' % NO_STOCK_BOOK)
    return (a or '1', NO_STOCK_BOOK or '3')

def cleanup():
    """清理测试数据：删除借阅/预约，重算库存，再把临时置 0 的书还原。"""
    db_query('DELETE FROM borrow WHERE reader_id = 1;')
    db_query('DELETE FROM reservation WHERE reader_id = 1;')
    db_query('UPDATE book bk SET bk.available_count = GREATEST(0, bk.total_count - '
             '(SELECT COUNT(*) FROM borrow x WHERE x.book_id = bk.book_id AND x.status IN (0,2)));')
    if NO_STOCK_BOOK and NO_STOCK_ORIGINAL:
        db_query('UPDATE book SET available_count = %s WHERE book_id = %s;'
                 % (NO_STOCK_ORIGINAL, NO_STOCK_BOOK))

class NR(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *a, **k): return None

def dual():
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
    return re.sub(r'\s+', ' ', m.group(1)) if m else '(无提示)'

IN_STOCK, NO_STOCK = pick_books()
print('本次测试用书：有库存 bookId=%s，无库存 bookId=%s' % (IN_STOCK, NO_STOCK))

r_nf, r_f = dual()
print('=== 1. 读者登录 ===')
c, _ = req(r_nf, '/login', {'cardNo':'R20250001','password':'123456'})
ok('登录返回 302') if c == 302 else bad('登录 %s' % c)

print('=== 2. 借书 5 项校验 ===')
c, b = req(r_nf, '/reader/borrow', {'action':'borrow','bookId':IN_STOCK})
ok('有库存 → 借书成功') if '成功' in b else bad('借书: ' + notice(b))
c, b = req(r_nf, '/reader/borrow', {'action':'borrow','bookId':IN_STOCK})
ok('重复借同一本 → 拦截') if ('尚未归还' in b or '已借' in b or '重复' in b) else bad('重复借: ' + notice(b))
c, b = req(r_nf, '/reader/borrow', {'action':'borrow','bookId':NO_STOCK})
ok('无库存 → 拦截并提示预约') if ('可借' in b or '库存' in b) else bad('无库存: ' + notice(b))
c, b = req(r_nf, '/reader/borrow', {'action':'borrow','bookId':'999999'})
ok('图书不存在 → 拦截') if ('不存在' in b or '失败' in b) else bad('不存在: ' + notice(b))

print('=== 3. 我的借阅 → 还书 → 重复还书 ===')
c, b = req(r_f, '/reader/myLoan')
ids = re.findall(r'name="borrowId"\s+value="(\d+)"', b)
ok('我的借阅 200，%d 条记录' % len(ids)) if ids else bad('未解析到 borrowId')
if ids:
    c, rb = req(r_nf, '/reader/return', {'action':'return','borrowId':ids[0]})
    ok('还书成功') if '成功' in rb else bad('还书: ' + notice(rb))
    c, rb2 = req(r_nf, '/reader/return', {'action':'return','borrowId':ids[0]})
    ok('重复还书 → 拦截') if ('已归还' in rb2 or '失败' in rb2) else bad('重复还书: ' + notice(rb2))

print('=== 4. 续借规则 ===')
# 先重新借一本，保证有可续借的记录（第 3 步已把前面的记录还掉）
c, _ = req(r_nf, '/reader/borrow', {'action':'borrow','bookId':IN_STOCK})
c, b2 = req(r_f, '/reader/myLoan')
ids2 = re.findall(r'name="borrowId"\s+value="(\d+)"', b2)
if ids2:
    c, x1 = req(r_nf, '/reader/renew', {'action':'renew','borrowId':ids2[0]})
    ok('首次续借成功') if '成功' in x1 else bad('续借: ' + notice(x1))
    c, x2 = req(r_nf, '/reader/renew', {'action':'renew','borrowId':ids2[0]})
    ok('第二次续借 → 拦截（超次数）') if ('次数' in x2 or '上限' in x2 or '失败' in x2) else bad('续借次数: ' + notice(x2))
else:
    bad('无借阅记录可测续借')

print('=== 5. 预约规则 ===')
c, b = req(r_nf, '/reader/reserve', {'action':'reserve','bookId':IN_STOCK})
ok('有库存的书 → 预约被拦') if ('可借' in b or '库存' in b or '直接借阅' in b or 'AVAILABLE' in b) else bad('有库存仍可预约: ' + notice(b))
c, b = req(r_nf, '/reader/reserve', {'action':'reserve','bookId':NO_STOCK})
ok('无库存的书 → 预约成功') if '成功' in b else bad('预约: ' + notice(b))
c, b = req(r_nf, '/reader/reserve', {'action':'reserve','bookId':NO_STOCK})
ok('重复预约 → 拦截') if ('重复' in b or '已有' in b or '失败' in b) else bad('重复预约: ' + notice(b))

print('=== 6. 管理员 ===')
a_nf, a_f = dual()
c, _ = req(a_nf, '/admin-login', {'username':'admin','password':'admin123'})
ok('管理员登录 302') if c == 302 else bad('管理员登录 %s' % c)
c, _ = req(a_f, '/admin/book/list')
ok('图书列表 200') if c == 200 else bad('图书列表 %s' % c)
c, _ = req(a_nf, '/reader/myLoan')
ok('管理员访问读者页 → 拦截') if c in (302, 403) else bad('越权 %s' % c)

cleanup()
print()
print('======== PASS=%d FAIL=%d ========' % (P, F))
