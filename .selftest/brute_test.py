# -*- coding: utf-8 -*-
"""暴力测试：异常参数、越权、死链、异常泄露、返回主页入口。"""
import http.cookiejar, urllib.request, urllib.parse, re, sys, json

BASE = sys.argv[1] if len(sys.argv) > 1 else 'http://localhost:8080/smart-library'
P = F = 0
fails = []

class NoRedir(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *a, **k):
        return None

_SHARED_JAR = {}

def newop(follow=False, jar=None):
    """follow=False 用不跟随跳转的 opener；同一 jar 可拿到两个 opener 共享登录态。"""
    cj = jar if jar is not None else http.cookiejar.CookieJar()
    hs = [urllib.request.HTTPCookieProcessor(cj)]
    if not follow:
        hs.insert(0, NoRedir())
    return urllib.request.build_opener(*hs)

def pair():
    """返回共享同一 CookieJar 的 (不跟随, 跟随) 两个 opener。"""
    jar = http.cookiejar.CookieJar()
    return newop(False, jar), newop(True, jar)

def call(op, path, data=None, timeout=25):
    body = urllib.parse.urlencode(data).encode() if data else None
    try:
        r = op.open(BASE + path, data=body, timeout=timeout)
        return r.getcode(), r.read()
    except urllib.error.HTTPError as e:
        try:
            return e.code, e.read()
        except Exception:
            return e.code, b''
    except Exception as e:
        return 0, str(e).encode()

LEAK = re.compile(r'Exception|java\.lang\.|at com\.library\.|org\.apache\.catalina')

def expect_ok(name, path, op, allow=(200,)):
    global P, F
    code, body = call(op, path)
    txt = body.decode('utf-8', 'ignore')
    if code not in allow:
        F += 1; fails.append('%s %s -> %s (期望 %s)' % (name, path, code, allow))
        print('  [FAIL] %s %s -> %s' % (name, path, code)); return txt
    bad = []
    if code == 200 and len(txt) < 200: bad.append('页面过短(%d)' % len(txt))
    if LEAK.search(txt): bad.append('泄露异常堆栈')
    if '系统繁忙' in txt: bad.append('落到 500 页')
    if bad:
        F += 1; fails.append('%s %s: %s' % (name, path, '、'.join(bad)))
        print('  [FAIL] %s %s: %s' % (name, path, '、'.join(bad)))
    else:
        P += 1; print('  [OK]   %s %s -> %s' % (name, path, code))
    return txt

print('=== 1. 登录流程 ===')
r, rf = pair()
t = expect_ok('登录页', '/login', r)
if 'public/stats' in t:
    P += 1; print('  [OK]   登录页引用统计接口')
else:
    F += 1; fails.append('登录页未引用 /public/stats'); print('  [FAIL] 登录页未引用统计接口')

code, _ = call(r, '/login', {'cardNo':'R20250001','password':'123456'})
if code == 302:
    P += 1; print('  [OK]   正常登录 302')
else:
    F += 1; fails.append('正常登录 %s' % code); print('  [FAIL] 正常登录 %s' % code)

print('=== 2. 登录异常参数 ===')
cases = [
    ({'cardNo':'','password':''}, '空账号空密码'),
    ({'cardNo':'R20250001','password':''}, '空密码'),
    ({'cardNo':'','password':'123456'}, '空账号'),
    ({'cardNo':'NOT_EXIST','password':'x'}, '账号不存在'),
    ({'cardNo':'R20250001','password':'wrongpwd'}, '密码错误'),
    ({'cardNo':"' OR '1'='1",'password':"' OR '1'='1"}, 'SQL 注入'),
    ({'cardNo':'<script>alert(1)</script>','password':'x'}, 'XSS 串'),
    ({'cardNo':'A'*500,'password':'B'*500}, '超长输入'),
]
for data, desc in cases:
    code, body = call(newop(), '/login', data)
    txt = body.decode('utf-8','ignore')
    bad = []
    if code not in (200, 302): bad.append('状态 %s' % code)
    if LEAK.search(txt): bad.append('泄露异常')
    if '<script>alert(1)</script>' in txt: bad.append('XSS 未转义')
    if bad:
        F += 1; fails.append('登录[%s]: %s' % (desc, '、'.join(bad))); print('  [FAIL] 登录[%s]: %s' % (desc, '、'.join(bad)))
    else:
        P += 1; print('  [OK]   登录[%s] -> %s' % (desc, code))

print('=== 3. 读者端各页 + 异常参数 ===')
r2, r2f = pair()
call(r2, '/login', {'cardNo':'R20250001','password':'123456'})
Q = urllib.parse.quote
pages = [
    '/books', '/books?pageNo=0', '/books?pageNo=-1', '/books?pageNo=99999',
    '/books?pageNo=abc', '/books?keyword=' + Q('红楼梦'),
    '/books?keyword=' + Q("' OR 1=1 --"),
    '/books?category=' + Q('计算机') + '&onlyAvailable=1',
    '/book/detail?id=1',
    '/reader/borrow', '/reader/myLoan',
    '/module-d/credit', '/module-d/fines',
]
for p in pages:
    expect_ok('读者', p, r2, allow=(200,))

# 详情页无效 id：应落到 404 友好页，而不是 500 或空白
for bad_id in ['0', '-1', '999999', 'abc', '']:
    code, body = call(r2, '/book/detail?id=' + bad_id)
    txt = body.decode('utf-8', 'ignore')
    if code == 404 and ('页面不存在' in txt or '返回' in txt):
        P += 1; print('  [OK]   详情无效 id=%r -> 404 友好页' % bad_id)
    elif code == 200:
        P += 1; print('  [OK]   详情无效 id=%r -> 200（已降级显示）' % bad_id)
    else:
        F += 1; fails.append('详情无效 id=%r -> %s' % (bad_id, code)); print('  [FAIL] 详情无效 id=%r -> %s' % (bad_id, code))

print('=== 4. 写操作缺参数 ===')
writes = [
    ('/reader/borrow', {'action':'borrow'}, '借书缺 bookId'),
    ('/reader/borrow', {'action':'borrow','bookId':'abc'}, 'bookId 非数字'),
    ('/reader/return', {'action':'return'}, '还书缺 borrowId'),
    ('/reader/return', {'action':'return','borrowId':'999999'}, '还书不存在记录'),
    ('/reader/renew', {'action':'renew'}, '续借缺参数'),
    ('/reader/reserve', {'action':'reserve'}, '预约缺 bookId'),
]
for path, data, desc in writes:
    code, body = call(r2, path, data)
    txt = body.decode('utf-8','ignore')
    bad = []
    if code not in (200, 302): bad.append('状态 %s' % code)
    if LEAK.search(txt): bad.append('泄露异常')
    if '系统繁忙' in txt: bad.append('落到 500 页')
    if bad:
        F += 1; fails.append('%s: %s' % (desc, '、'.join(bad))); print('  [FAIL] %s: %s' % (desc, '、'.join(bad)))
    else:
        P += 1; print('  [OK]   %s -> %s' % (desc, code))

print('=== 5. 管理端各页 + 异常参数 ===')
a, af = pair()
call(a, '/admin-login', {'username':'admin','password':'admin123'})
admin_pages = [
    '/admin/book/list', '/admin/book/list?page=0', '/admin/book/list?page=-1',
    '/admin/book/list?page=99999', '/admin/book/list?status=abc',
    '/admin/book/form', '/admin/book/form?bookId=1',
    '/admin/reader/list', '/admin/reader/list?page=0', '/admin/reader/list?status=abc',
    '/admin/admin/list', '/admin/oplog/list',
    '/admin/report/top', '/admin/report/overdue',
    '/admin/report/daily', '/admin/report/stock',
    '/admin/report/daily?days=0', '/admin/report/daily?days=-5',
    '/admin/report/top?topN=0', '/admin/report/top?topN=abc',
]
for p in admin_pages:
    expect_ok('管理', p, a, allow=(200,))

# 管理端编辑页无效 bookId：允许 200（空表单）或 302（跳回列表提示）
for bad_id in ['0', '-1', '999999', 'abc']:
    code, body = call(a, '/admin/book/form?bookId=' + bad_id)
    if code in (200, 302):
        P += 1; print('  [OK]   编辑页无效 bookId=%r -> %s' % (bad_id, code))
    else:
        F += 1; fails.append('编辑页无效 bookId=%r -> %s' % (bad_id, code)); print('  [FAIL] 编辑页无效 bookId=%r -> %s' % (bad_id, code))

print('=== 6. 权限边界 ===')
for path in ['/books', '/reader/myLoan', '/module-d/credit', '/admin/book/list', '/public/stats']:
    code, _ = call(newop(), path)
    want = 200 if path == '/public/stats' else 302
    if code == want:
        P += 1; print('  [OK]   未登录 %s -> %s' % (path, code))
    else:
        F += 1; fails.append('未登录 %s -> %s 期望 %s' % (path, code, want)); print('  [FAIL] 未登录 %s -> %s' % (path, code))

for path in ['/reader/myLoan', '/module-d/credit', '/module-d/fines']:
    code, _ = call(a, path)
    if code in (302, 403):
        P += 1; print('  [OK]   管理员越权 %s -> %s' % (path, code))
    else:
        F += 1; fails.append('管理员越权 %s -> %s' % (path, code)); print('  [FAIL] 管理员越权 %s -> %s' % (path, code))

print('=== 7. 链接可达性 ===')
seen = set(); broken = []
starts = [('/login', rf), ('/books', r2f), ('/reader/myLoan', r2f),
          ('/module-d/credit', rf), ('/admin/book/list', af), ('/admin/report/top', af)]
for start, op in starts:
    code, body = call(op, start)
    html = body.decode('utf-8', 'ignore')
    for m in re.findall(r'(?:href|src|action)="([^"#]+)"', html):
        if m.startswith(('http', 'javascript', 'mailto', 'data:')):
            continue
        if m.startswith('/smart-library'):
            m = m[len('/smart-library'):]
        if not m.startswith('/') or m in seen:
            continue
        seen.add(m)
        c2, _ = call(op, m)
        if c2 not in (200, 302, 304):
            broken.append((start, m, c2))
if broken:
    for s, m, c in broken[:15]:
        F += 1; fails.append('死链 %s (在 %s) -> %s' % (m, s, c)); print('  [FAIL] 死链 %s (在 %s) -> %s' % (m, s, c))
else:
    P += 1; print('  [OK]   检查 %d 个链接，无死链' % len(seen))

print('=== 8. 静态资源 ===')
for res in ['/css/common.css', '/static/css/admin.css', '/static/css/borrow.css',
            '/css/module-d.css', '/upload/cover/b001.jpg', '/upload/cover/default.jpg']:
    code, body = call(newop(), res)
    if code == 200 and len(body) > 100:
        P += 1; print('  [OK]   %s %d字节' % (res, len(body)))
    else:
        F += 1; fails.append('静态资源 %s -> %s' % (res, code)); print('  [FAIL] %s -> %s' % (res, code))

print('=== 9. 数据接口 ===')
code, body = call(newop(True), '/public/stats')
if code == 200:
    try:
        d = json.loads(body.decode('utf-8'))
        if d.get('ok') and 'overview' in d and 'top' in d and 'daily' in d:
            P += 1; print('  [OK]   /public/stats 结构完整（图书 %s 种，排行 %d 条）'
                          % (d['overview']['bookKinds'], len(d['top'])))
        else:
            F += 1; fails.append('stats 结构缺失'); print('  [FAIL] stats 结构缺失')
    except Exception as e:
        F += 1; fails.append('stats JSON 解析失败 %s' % e); print('  [FAIL] JSON 解析失败 %s' % e)
else:
    F += 1; fails.append('stats 状态 %s' % code); print('  [FAIL] stats -> %s' % code)

print('=== 10. 返回主页入口 ===')
for path, op in [('/books', r2f), ('/reader/myLoan', r2f), ('/reader/borrow', r2f),
                 ('/module-d/credit', r2f), ('/module-d/fines', r2f),
                 ('/admin/book/list', af), ('/admin/report/top', af)]:
    code, body = call(op, path)
    txt = body.decode('utf-8', 'ignore')
    if '主页' in txt or '返回首页' in txt:
        P += 1; print('  [OK]   %s 含主页入口' % path)
    else:
        F += 1; fails.append('%s 缺少主页入口' % path); print('  [FAIL] %s 缺少主页入口' % path)

print()
print('=' * 52)
print('暴力测试 PASS=%d FAIL=%d' % (P, F))
print('=' * 52)
if fails:
    print('失败明细：')
    for x in fails:
        print('  -', x)
