# -*- coding: utf-8 -*-
"""全量编译 + 打 war 包（本地与线上部署共用）。

背景：曾经用增量编译产物打过一次包，结果线上的 Reader.class 还是旧版本
（没有 avatar 字段），JSP 里 ${me.avatar} 直接抛 PropertyNotFoundException，
整站 500。为杜绝此类问题，本脚本每次都：

1. 清空 out/ 与 pkg/，强制全量编译全部模块的 src/main/java；
2. 编译失败立即退出，不会产出半成品 war；
3. 把 db/*.sql 一起打进包，供服务器端 remote_deploy.py 自动执行迁移；
4. 打包前校验关键类（Reader 必须有 avatar），校验不过直接失败。

用法：
    python deploy/build_war.py
产物：
    dist/smart-library.war
"""
import io
import os
import re
import shutil
import subprocess
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
BUILD = os.path.join(ROOT, 'build')
OUT = os.path.join(BUILD, 'out')
PKG = os.path.join(BUILD, 'pkg')
WAR = os.path.join(ROOT, 'dist', 'smart-library.war')

def _find_jdk8():
    """自动查找 JDK 8：JAVA_HOME 优先，其次常见目录，用 release 文件校验版本。"""
    cands = []
    env = os.environ.get('JAVA_HOME', '')
    if env:
        cands.append(env)
    profile = os.environ.get('USERPROFILE', '')
    cands += [
        os.path.join(profile, 'jdk', 'jdk8u504-b01'),
        r'C:\Program Files\Java\jdk1.8.0_212',
        r'C:\Program Files\Java\jdk1.8.0_202',
        r'C:\Program Files\Java\jdk-8',
        r'C:\jdk1.8',
        r'D:\jdk1.8',
    ]
    for root in (os.path.join(profile, 'jdk'), r'C:\Program Files\Java', 'D:\\', 'C:\\'):
        if not os.path.isdir(root):
            continue
        try:
            names = os.listdir(root)
        except OSError:
            continue
        for name in names:
            if name.startswith(('jdk1.8', 'jdk8u', 'jdk-8', 'jdk8')):
                cands.append(os.path.join(root, name))
    for path in cands:
        if not os.path.isfile(os.path.join(path, 'bin', 'javac.exe')):
            continue
        release = os.path.join(path, 'release')
        if os.path.isfile(release):
            with open(release, 'r', errors='ignore') as f:
                if 'JAVA_VERSION="1.8' in f.read():
                    return path
        else:
            return path
    return ''


JAVA_HOME = _find_jdk8()
TOMCAT = os.environ.get('TOMCAT_HOME') or next(
    (p for p in (r'C:\Users\Johnny\tomcat\tomcat9',
                 r'D:\apache-tomcat-9.0.121',
                 r'C:\apache-tomcat-9.0.121',
                 r'D:\Tomcat\apache-tomcat-9.0.121')
     if os.path.isdir(p)), '')

# 各成员模块目录（含 src/main/java 的都会被收集）
MODULES = [
    '胡子墨：数据层 + 公共底座',
    '卢俊翔：借阅核心业务',
    '徐翊晋：信用与罚金',
    '冯四超：读者端账号与检索',
    '黄子健：管理端全量',
]

# 打包后必须存在的类与方法（防止旧产物混入）
MUST_HAVE = [
    ('com/library/entity/Reader.class', 'getAvatar'),
    ('com/library/dao/impl/BookDaoImpl.class', 'findByKeyword'),
    ('com/library/util/ConnectionPool.class', 'borrow'),
]


def run(cmd, cwd=None):
    """执行命令，返回 (返回码, 输出)。"""
    p = subprocess.run(cmd, cwd=cwd, capture_output=True, text=True, shell=isinstance(cmd, str))
    return p.returncode, (p.stdout or '') + (p.stderr or '')


def clean():
    """清空编译与打包目录。"""
    for d in (OUT, PKG):
        if os.path.isdir(d):
            shutil.rmtree(d)
        os.makedirs(d)


def collect_sources():
    """把全部模块的 java 源文件复制到 ASCII 路径 build/src 下。

    为什么要复制：各成员模块目录名是中文，javac 读取 @sources 参数文件时
    用平台默认字符集（中文 Windows 下是 GBK），中文路径会被拆坏，
    报「无效的标记」。统一拷到一个纯 ASCII 目录后再编译，最稳。
    """
    staging = os.path.join(BUILD, 'src')
    if os.path.isdir(staging):
        shutil.rmtree(staging)
    os.makedirs(staging)
    sources = []
    for module in MODULES:
        base = os.path.join(ROOT, module, 'src', 'main', 'java')
        if not os.path.isdir(base):
            continue
        for dirpath, _dirnames, filenames in os.walk(base):
            for name in filenames:
                if not name.endswith('.java'):
                    continue
                src = os.path.join(dirpath, name)
                rel = os.path.relpath(src, base)
                dst = os.path.join(staging, rel)
                os.makedirs(os.path.dirname(dst), exist_ok=True)
                shutil.copy2(src, dst)
                sources.append(dst)
    return sources


def classpath():
    """Servlet/JSP API + 公共 jar。"""
    parts = [
        os.path.join(TOMCAT, 'lib', 'servlet-api.jar'),
        os.path.join(TOMCAT, 'lib', 'jsp-api.jar'),
        os.path.join(TOMCAT, 'lib', 'el-api.jar'),
    ]
    lib = os.path.join(ROOT, '胡子墨：数据层 + 公共底座', 'lib')
    if os.path.isdir(lib):
        for name in sorted(os.listdir(lib)):
            if name.endswith('.jar'):
                parts.append(os.path.join(lib, name))
    return os.pathsep.join(parts)


def compile_all():
    """全量编译，失败返回 False。"""
    sources = collect_sources()
    if not sources:
        print('ERROR: 没有找到任何 java 源文件')
        return False
    list_file = os.path.join(BUILD, 'sources.txt')
    with io.open(list_file, 'w', encoding='ascii', errors='ignore', newline='\n') as f:
        for s in sources:
            f.write(s + '\n')
    if not JAVA_HOME:
        print('ERROR: 找不到 JDK 8，请设置 JAVA_HOME 指向 JDK 8 目录后重试')
        return False
    javac = os.path.join(JAVA_HOME, 'bin', 'javac.exe')
    cmd = [javac, '-source', '1.8', '-target', '1.8', '-encoding', 'UTF-8',
           '-nowarn', '-cp', classpath(), '-d', OUT, '@' + list_file]
    code, output = run(cmd, cwd=BUILD)
    if code != 0:
        print('ERROR: 编译失败（%d 个源文件）' % len(sources))
        print(output[:4000])
        return False
    total = 0
    for _dirpath, _dirnames, filenames in os.walk(OUT):
        total += len([n for n in filenames if n.endswith('.class')])
    print('编译成功：%d 个源文件 -> %d 个 class' % (len(sources), total))
    return True


def verify_classes():
    """校验关键类存在且包含必需方法。"""
    javap = os.path.join(JAVA_HOME, 'bin', 'javap.exe')
    ok = True
    for rel, method in MUST_HAVE:
        path = os.path.join(OUT, rel)
        if not os.path.isfile(path):
            print('ERROR: 缺少类 %s' % rel)
            ok = False
            continue
        code, output = run([javap, '-p', '-classpath', OUT, rel[:-6].replace('/', '.')])
        if code != 0 or method not in output:
            print('ERROR: %s 缺少方法 %s（可能是旧产物）' % (rel, method))
            ok = False
    if ok:
        print('校验通过：Reader.getAvatar / BookDaoImpl.findByKeyword / ConnectionPool.borrow')
    return ok


def package_war():
    """组装 web 目录并打 zip。"""
    classes = os.path.join(PKG, 'WEB-INF', 'classes')
    libs = os.path.join(PKG, 'WEB-INF', 'lib')
    os.makedirs(classes)
    os.makedirs(libs)

    # 1) 编译产物
    shutil.copytree(OUT, classes, dirs_exist_ok=True)

    # 2) web 资源（主 web 根 + 冯四超模块的 reader 目录）
    web = os.path.join(ROOT, 'web')
    shutil.copytree(web, PKG, dirs_exist_ok=True)
    reader = os.path.join(ROOT, '冯四超：读者端账号与检索', 'web', 'reader')
    if os.path.isdir(reader):
        shutil.copytree(reader, os.path.join(PKG, 'reader'), dirs_exist_ok=True)

    # 3) 依赖 jar
    lib = os.path.join(ROOT, '胡子墨：数据层 + 公共底座', 'lib')
    for name in sorted(os.listdir(lib)):
        if name.endswith('.jar'):
            shutil.copy2(os.path.join(lib, name), libs)

    # 4) 数据库迁移脚本（服务器部署时自动执行）
    db_src = os.path.join(ROOT, '胡子墨：数据层 + 公共底座', 'db')
    db_dst = os.path.join(classes, 'db')
    if os.path.isdir(db_src):
        os.makedirs(db_dst, exist_ok=True)
        for name in sorted(os.listdir(db_src)):
            if name.endswith('.sql') and name.startswith('migration_'):
                shutil.copy2(os.path.join(db_src, name), db_dst)

    # 5) 服务器端发布脚本
    deploy_src = os.path.join(ROOT, 'deploy', 'remote_deploy.py')
    deploy_dst = os.path.join(PKG, '_deploy')
    os.makedirs(deploy_dst, exist_ok=True)
    shutil.copy2(deploy_src, deploy_dst)

    # 6) 打 zip 并改名 war
    os.makedirs(os.path.dirname(WAR), exist_ok=True)
    if os.path.exists(WAR):
        os.remove(WAR)
    base = WAR[:-4]
    shutil.make_archive(base, 'zip', PKG)
    os.rename(base + '.zip', WAR)
    size = os.path.getsize(WAR) / 1024.0 / 1024.0
    count = sum(len(f) for _d, _s, f in os.walk(PKG))
    print('war 已生成：%s（%d 个文件，%.1f MB）' % (WAR, count, size))
    return True


def main():
    print('=== 1/4 清理 ===')
    clean()
    print('=== 2/4 全量编译 ===')
    if not compile_all():
        return 1
    print('=== 3/4 产物校验 ===')
    if not verify_classes():
        return 1
    print('=== 4/4 打包 ===')
    if not package_war():
        return 1
    print('完成')
    return 0


if __name__ == '__main__':
    sys.exit(main())