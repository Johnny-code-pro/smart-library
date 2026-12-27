# -*- coding: utf-8 -*-
import ssl, urllib.request, urllib.parse, http.cookiejar, sys

BASE = 'https://library.momostation.asia'
ctx = ssl.create_default_context()

def make_opener():
    cj = http.cookiejar.CookieJar()
    return urllib.request.build_opener(
        urllib.request.HTTPCookieProcessor(cj),
        urllib.request.HTTPSHandler(context=ctx))

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

def req(opener, path, data=None, follow=False):
    url = BASE + path
    body = urllib.parse.urlencode(data).encode() if data else None
    r = urllib.request.Request(url, data=body)
    r.add_header('User-Agent', 'livetest/1.0')
    opener2 = opener if follow else urllib.request.build_opener(
        NoRedirect, urllib.request.HTTPCookieProcessor(opener.handlers[0].cookiejar), 
        urllib.request.HTTPSHandler(context=ctx)) if False else opener
    try:
        resp = opener.open(r, timeout=20)
        return resp.getcode(), resp.read()
    except urllib.error.HTTPError as e:
        return e.code, b''
    except Exception as e:
        return 0, str(e).encode()

P = F = 0
fails = []
def chk(name, path, want, opener=None, follow=True):
    global P, F
    op = opener or urllib.request.build_opener(urllib.request.HTTPRedirectHandler(), urllib.request.HTTPSHandler(context=ctx))
    try:
        r = urllib.request.Request(BASE + path, headers={'User-Agent':'livetest/1.0'})
        resp = op.open(r, timeout=20)
        code, body = resp.getcode(), resp.read()
    except urllib.error.HTTPError as e:
        code, body = e.code, b''
    except Exception as e:
        code, body = 0, str(e).encode()
    ok = (code == want)
    P += ok; F += (not ok)
    print(('  [OK]   ' if ok else '  [FAIL] ') + '%-36s %s' % (path, code if ok else 'got=%s want=%s' % (code, want)))
    if not ok: fails.append((path, code, want))
    return body

class NoRedir(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *a, **k): return None

def post(op, path, data, want=302):
    global P, F
    body = urllib.parse.urlencode(data).encode()
    r = urllib.request.Request(BASE + path, data=body, headers={'User-Agent':'livetest/1.0'})
    try:
        resp = op.open(r, timeout=20)
        code = resp.getcode()
    except urllib.error.HTTPError as e:
        code = e.code
    except Exception as e:
        code = 0
    ok = (code == want); P += ok; F += (not ok)
    print(('  [OK]   ' if ok else '  [FAIL] ') + 'POST %-31s %s' % (path, code if ok else 'got=%s want=%s' % (code, want)))
    return code

def opener_keepcookies():
    cj = http.cookiejar.CookieJar()
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj),
                                       urllib.request.HTTPRedirectHandler(),
                                       urllib.request.HTTPSHandler(context=ctx))

anon_r = opener_keepcookies()   # 未登录，含跳转
reader = opener_keepcookies()
admin = opener_keepcookies()

print('=== 1. 公开页 ===')
for u in ['/', '/login', '/register', '/adminLogin.jsp']:
    chk('', u, 200, anon_r)
chk('', '/env-check', 404, anon_r)

print('=== 2. 未登录访问受保护页（含跳转应落在登录页 200；不跳转应 302）===')
# 用不跳转的 opener 判断 302
no_redir = lambda: urllib.request.build_opener(NoRedir, urllib.request.HTTPSHandler(context=ctx))
for u in ['/books', '/reader/borrow', '/reader/myLoan', '/module-d/credit', '/module-d/fines', '/admin/book/list']:
    chk('', u, 302, no_redir())

print('=== 3. 读者登录 ===')
post(reader, '/login', {'cardNo':'R20250001','password':'123456'}, want=200)  # 跟随跳转后落在 /books(200)

print('=== 4. 读者端页面 ===')
for u in ['/books', '/books?keyword=Java', '/books?pageNo=2', '/book/detail?id=1', '/book/detail?id=100',
          '/reader/borrow', '/reader/myLoan', '/module-d/credit', '/module-d/fines']:
    chk('', u, 200, reader)

print('=== 5. 封面静态资源 ===')
for u in ['/upload/cover/b001.jpg', '/upload/cover/b100.jpg', '/upload/cover/default.jpg']:
    chk('', u, 200, reader)

print('=== 6. 借书闭环 ===')
body = post(reader, '/reader/borrow', {'action':'borrow','bookId':'2'}, want=200)
if isinstance(body, bytes):
    print('  结果页含「返回图书检索」:', 'YES' if '返回图书检索'.encode() in body else 'NO')
    print('  结果页含顶部导航 libnav :', 'YES' if b'libnav' in body else 'NO')
chk('', '/reader/myLoan', 200, reader)

print('=== 7. 管理员端 ===')
post(admin, '/admin-login', {'username':'admin','password':'admin123'}, want=200)
for u in ['/admin/book/list','/admin/reader/list','/admin/admin/list','/admin/oplog/list',
          '/admin/report/top','/admin/report/overdue','/admin/report/daily','/admin/report/stock',
          '/admin/book/form']:
    chk('', u, 200, admin)

print()
print('============ 线上结果 PASS=%d FAIL=%d ============' % (P, F))
if fails:
    print('失败清单:')
    for f in fails: print('   ', f)
