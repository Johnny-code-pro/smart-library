# -*- coding: utf-8 -*-
"""服务器端发布脚本（由 部署到云端.ps1 上传后以 sudo 执行）。
   职责：停服务 -> 解压 war -> 写数据库配置 -> 复制邮件配置 -> 移除 env-check -> 启服务 -> 自检。
"""
import io
import os
import re
import shutil
import subprocess
import sys
import time
import zipfile
import xml.dom.minidom as mini

BASE = '/opt/smart-library'
ROOT = os.path.join(BASE, 'webapps', 'ROOT')
WAR = '/tmp/smart-library.war'
DBPW = '/root/.lib_db_password'
MAIL = os.path.join(BASE, 'mail.properties')
AGENT = os.path.join(BASE, 'agent.properties')


def sh(cmd):
    """执行 shell 命令并返回结果。"""
    return subprocess.run(cmd, shell=True, capture_output=True, text=True)


def main():
    print('[1/6] 停止服务')
    sh('systemctl stop smart-library')
    time.sleep(2)

    print('[2/6] 解压部署包')
    if not os.path.isfile(WAR):
        print('    ERROR: 未找到 /tmp/smart-library.war')
        return 1
    if os.path.isdir(ROOT):
        shutil.rmtree(ROOT)
    os.makedirs(ROOT)
    with zipfile.ZipFile(WAR) as z:
        z.extractall(ROOT)

    print('[3/6] 写入数据库配置')
    if not os.path.isfile(DBPW):
        print('    ERROR: 未找到数据库密码文件 /root/.lib_db_password')
        return 1
    pw = io.open(DBPW, encoding='utf-8').read().strip()
    cfg = os.path.join(ROOT, 'WEB-INF', 'classes', 'db.properties')
    os.makedirs(os.path.dirname(cfg), exist_ok=True)
    with io.open(cfg, 'w', encoding='utf-8', newline='\n') as f:
        f.write('jdbc.driver=com.mysql.cj.jdbc.Driver\n')
        f.write('jdbc.url=jdbc:mysql://127.0.0.1:3306/smart_library'
                '?useUnicode=true&characterEncoding=utf8&useSSL=false'
                '&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true\n')
        f.write('jdbc.username=lib_app\n')
        f.write('jdbc.password=%s\n' % pw)
    os.chmod(cfg, 0o600)

    print('[4/7] 执行数据库 migrations')
    # 维护 schema_migrations 表，按顺序执行 war 包中 db/*.sql 里未记录的脚本
    migrations_root = os.path.join(ROOT, 'WEB-INF', 'classes', 'db')
    sh('sudo mysql -e "CREATE TABLE IF NOT EXISTS smart_library.schema_migrations '
       '(filename VARCHAR(255) PRIMARY KEY, executed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)"')
    if os.path.isdir(migrations_root):
        for filename in sorted(os.listdir(migrations_root)):
            if not filename.lower().endswith('.sql'):
                continue
            full = os.path.join(migrations_root, filename)
            exists = sh(
                'sudo mysql -N -e "SELECT 1 FROM smart_library.schema_migrations WHERE filename=\\\'%s\\\'"' % filename
            ).stdout.strip()
            if exists:
                print('    %s 已执行，跳过' % filename)
                continue
            ret = sh('sudo mysql < "%s"' % full)
            if ret.returncode != 0:
                print('    ERROR: 执行 %s 失败' % filename)
                print(ret.stderr or ret.stdout)
                return 1
            sh('sudo mysql -e "INSERT INTO smart_library.schema_migrations (filename) VALUES (\\\'%s\\\')"' % filename)
            print('    %s 执行成功' % filename)
    else:
        print('    未找到 db/ 目录，跳过 migrations')

    print('[5/7] 复制邮件配置')
    dst = os.path.join(ROOT, 'WEB-INF', 'classes', 'mail.properties')
    if os.path.isfile(MAIL):
        shutil.copy2(MAIL, dst)
        os.chmod(dst, 0o600)
        print('    mail.properties 已从持久副本复制（邮箱验证可用）')
    else:
        print('    mail.properties 不存在，邮箱验证将保持关闭')

    print('[6/7] 复制智能体配置')
    dst_agent = os.path.join(ROOT, 'WEB-INF', 'classes', 'agent.properties')
    if os.path.isfile(AGENT):
        shutil.copy2(AGENT, dst_agent)
        os.chmod(dst_agent, 0o600)
        print('    agent.properties 已从持久副本复制（AI 助手可用）')
    else:
        with io.open(dst_agent, 'w', encoding='utf-8', newline='\n') as f:
            f.write('agent.enabled=false\n')
            f.write('agent.api-key=\n')
        os.chmod(dst_agent, 0o600)
        print('    agent.properties 不存在，AI 助手将使用本地规则应答')

    print('[7/7] 移除公网环境自检页')
    wx = os.path.join(ROOT, 'WEB-INF', 'web.xml')
    s = io.open(wx, encoding='utf-8').read()
    s = re.sub(r'[ \t]*<servlet>\s*<servlet-name>EnvCheckServlet</servlet-name>.*?</servlet>\s*',
               '', s, flags=re.S)
    s = re.sub(r'[ \t]*<servlet-mapping>\s*<servlet-name>EnvCheckServlet</servlet-name>.*?</servlet-mapping>\s*',
               '', s, flags=re.S)
    io.open(wx, 'w', encoding='utf-8', newline='\n').write(s)
    mini.parse(wx)

    print('[8/8] 启动服务并等待就绪')
    sh('systemctl start smart-library')
    st = ''
    code = '000'
    # systemctl is-active 只表示进程在跑，Tomcat 还需数秒才监听端口，
    # 因此以「HTTP 能返回 200」作为真正就绪的判据。
    for i in range(60):
        time.sleep(2)
        st = sh('systemctl is-active smart-library').stdout.strip()
        if st != 'active':
            print('    服务异常退出（第 %d 秒）' % ((i + 1) * 2))
            break
        code = sh('curl -s -o /dev/null -w "%{http_code}" http://127.0.0.1:8081/login').stdout.strip()
        if code == '200':
            print('    service = %s, local /login = 200（耗时约 %d 秒）' % (st, (i + 1) * 2))
            return 0
    print('    service = %s, local /login = %s' % (st, code))
    print('    ERROR: 服务未在 120 秒内就绪')
    tail = sh('tail -20 /opt/smart-library/logs/catalina.out').stdout
    if tail:
        print('    最近日志：')
        for line in tail.strip().splitlines()[-10:]:
            print('      ' + line)
    return 1


if __name__ == '__main__':
    sys.exit(main())
