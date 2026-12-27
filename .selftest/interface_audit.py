# -*- coding: utf-8 -*-
"""
接口一致性审计（v2，用 XML 解析而不是正则，避免误报）：
1. web.xml：servlet 定义 / url-pattern 是否一一对应、有无重复、有无指向不存在的类
2. 源码中 extends HttpServlet 的类是否都注册（漏注册 = 404）
3. Filter 定义与挂载
4. 运行时：访客 / 读者 / 管理员三种身份把页面上的链接与表单 action 全请求一遍
"""
import io
import os
import re
import sys
import glob
import xml.etree.ElementTree as ET
import urllib.request
import urllib.parse
import urllib.error
import http.cookiejar

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BASE = sys.argv[1] if len(sys.argv) > 1 else 'http://localhost:8080/smart-library'
CTX = BASE.split('/smart-library')[0] + '/smart-library' if '/smart-library' in BASE else BASE


def read(p):
    return io.open(p, encoding='utf-8', errors='ignore').read()


def strip_ns(tag):
    return tag.split('}')[-1]


def audit_static():
    print('=' * 68)
    print('一、静态一致性（web.xml <-> 源码）')
    print('=' * 68)
    xml_path = os.path.join(ROOT, 'web', 'WEB-INF', 'web.xml')
    tree = ET.parse(xml_path)
    root = tree.getroot()

    servlets = {}
    for s in root:
        if strip_ns(s.tag) != 'servlet':
            continue
        name = cls = None
        for c in s:
            if strip_ns(c.tag) == 'servlet-name':
                name = (c.text or '').strip()
            elif strip_ns(c.tag) == 'servlet-class':
                cls = re.sub(r'\s+', '', c.text or '')
        servlets[name] = cls

    mappings = []
    for m in root:
        if strip_ns(m.tag) != 'servlet-mapping':
            continue
        name = pat = None
        for c in m:
            if strip_ns(c.tag) == 'servlet-name':
                name = (c.text or '').strip()
            elif strip_ns(c.tag) == 'url-pattern':
                pat = (c.text or '').strip()
        mappings.append((name, pat))

    print('servlet 定义 %d 个，url-pattern %d 条' % (len(servlets), len(mappings)))

    # 源码 servlet 类
    src_classes = {}
    for f in glob.glob(os.path.join(ROOT, '**', 'src', 'main', 'java', 'com', 'library', '**', '*.java'),
                       recursive=True):
        t = read(f)
        if re.search(r'extends\s+HttpServlet', t) or f.endswith('Servlet.java'):
            rel = f.replace('\\', '/').split('com/library/')[1][:-5]
            src_classes['com.library.' + rel.replace('/', '.')] = f

    registered = set(v for v in servlets.values() if v)
    print('源码中 extends HttpServlet 的类 %d 个' % len(src_classes))

    not_reg = sorted(c for c in src_classes if c not in registered)
    print('\n[漏注册] 源码有、web.xml 没注册：%d 个' % len(not_reg))
    for c in not_reg:
        note = '  （抽象基类/占位基类，不需要注册）' if 'Base' in c or 'Abstract' in c else '  <== 需要补注册'
        print('   %-52s%s' % (c, note))

    ghost = sorted(c for c in registered if c not in src_classes)
    print('[断链] web.xml 指向、源码找不到：%d 个' % len(ghost))
    for c in ghost:
        print('   ' + c)

    pats = [p for _, p in mappings]
    dup = sorted(set(p for p in pats if pats.count(p) > 1))
    print('[重复 url-pattern] %d 个 %s' % (len(dup), dup))

    used = set(n for n, _ in mappings)
    unused = sorted(n for n in servlets if n not in used)
    print('[定义但没映射] %d 个 %s' % (len(unused), unused))

    # filter
    filters = {}
    for f in root:
        if strip_ns(f.tag) != 'filter':
            continue
        name = cls = None
        for c in f:
            if strip_ns(c.tag) == 'filter-name':
                name = (c.text or '').strip()
            elif strip_ns(c.tag) == 'filter-class':
                cls = (c.text or '').strip()
        filters[name] = cls
    fmaps = []
    for f in root:
        if strip_ns(f.tag) != 'filter-mapping':
            continue
        name = pat = None
        for c in f:
            if strip_ns(c.tag) == 'filter-name':
                name = (c.text or '').strip()
            elif strip_ns(c.tag) == 'url-pattern':
                pat = (c.text or '').strip()
        fmaps.append((name, pat))
    print('\nFilter 定义 %d 个' % len(filters))
    for n, c in filters.items():
        mine = [p for mn, p in fmaps if mn == n]
        print('   %-24s %-52s %s' % (n, (c or '').split('.')[-1], mine))

    listeners = [(c.text or '').strip() for c in root if strip_ns(c.tag) == 'listener'
                 for c2 in c for _ in [0] if False]
    listeners = []
    for l in root:
        if strip_ns(l.tag) == 'listener':
            for c in l:
                if strip_ns(c.tag) == 'listener-class':
                    listeners.append((c.text or '').strip())
    print('Listener: %s' % listeners)

    return len([c for c in not_reg if 'Base' not in c and 'Abstract' not in c]) + len(ghost) + len(dup)


def crawl():
    print('\n' + '=' * 68)
    print('二、运行时接口巡检  %s' % BASE)
    print('=' * 68)

    def newop():
        return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

    guest, reader, admin = newop(), newop(), newop()

    def login(op, path, data):
        try:
            op.open(BASE + path, data=urllib.parse.urlencode(data).encode(), timeout=25).read()
        except Exception as e:
            print('   登录失败 %s -> %s' % (path, e))

    login(reader, '/login', {'cardNo': 'R20250001', 'password': '123456'})
    login(admin, '/adminLogin.jsp', {'username': 'admin', 'password': 'admin123'})

    seeds = {
        'guest': (guest, ['/', '/login', '/register', '/adminLogin.jsp', '/public/stats']),
        'reader': (reader, ['/', '/books', '/book/detail?id=1', '/reader/myLoan', '/reader/borrow',
                            '/module-d/credit', '/module-d/fines']),
        'admin': (admin, ['/admin/book/list', '/admin/reader/list', '/admin/admin/list',
                          '/admin/oplog/list', '/admin/report/top', '/admin/report/overdue',
                          '/admin/report/daily', '/admin/report/stock', '/admin/book/form']),
    }

    def norm(h):
        h = h.strip()
        if not h or h.startswith('#') or h.startswith('mailto:') or h.startswith('javascript:'):
            return None
        if h.startswith('http'):
            return None
        if h.startswith('?'):
            return None
        if '/smart-library' in h:
            h = h.split('/smart-library', 1)[1] or '/'
        elif h.startswith('/'):
            if h.startswith('/css') or h.startswith('/static') or h.startswith('/js'):
                return None
            h = h
        else:
            return None
        return h.split('#')[0]

    seen = set()
    dead = []
    total = 0
    for role, (op, paths) in seeds.items():
        queue = list(paths)
        depth = 0
        while queue and depth < 2:
            nxt = []
            for u in queue:
                if u in seen:
                    continue
                seen.add(u)
                total += 1
                code = None
                body = ''
                try:
                    r = op.open(BASE + u, timeout=25)
                    code = r.getcode()
                    body = r.read().decode('utf-8', 'ignore')
                except urllib.error.HTTPError as e:
                    code = e.code
                except Exception:
                    code = 0
                if code is None or code >= 400 or code == 0:
                    dead.append((role, u, code))
                    print('   [FAIL] %-7s %-36s %s' % (role, u, code))
                if body:
                    for h in re.findall(r'href="([^"]+)"', body):
                        n = norm(h)
                        if n and n not in seen:
                            nxt.append(n)
                    for a in re.findall(r'action="([^"]+)"', body):
                        n = norm(a)
                        if n and n not in seen:
                            nxt.append(n)
            queue = nxt[:40]
            depth += 1
    print('\n共请求 %d 个路径，异常 %d 个' % (total, len(dead)))
    return len(dead)


if __name__ == '__main__':
    a = audit_static()
    b = crawl()
    print('\n' + '=' * 68)
    print('结论：静态问题 %d 个，运行时异常 %d 个' % (a, b))
    print('=' * 68)