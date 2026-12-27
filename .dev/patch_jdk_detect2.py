# -*- coding: utf-8 -*-
"""启动系统.bat 与 deploy/build_war.py 也做 JDK/Tomcat 自动探测。"""
import io
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# ---------------- 启动系统.bat ----------------
BAT = os.path.join(ROOT, '启动系统.bat')
OLD = (
    'if exist "C:\\Users\\Johnny\\tomcat\\tomcat9\\bin\\catalina.bat" (\n'
    '    set "CATALINA_HOME=C:\\Users\\Johnny\\tomcat\\tomcat9"\n'
    '    set "JAVA_HOME=C:\\Users\\Johnny\\jdk\\jdk8u504-b01"\n'
    ') else (\n'
    '    set "CATALINA_HOME=D:\\apache-tomcat-9.0.121"\n'
    '    set "JAVA_HOME=C:\\Program Files\\Java\\jdk1.8.0_212"\n'
    ')'
)
NEW = '''set "CATALINA_HOME="
set "JAVA_HOME="

rem 1) 找 Tomcat 9：按顺序取第一个存在的
for %%D in ("%USERPROFILE%\\tomcat\\tomcat9" "D:\\apache-tomcat-9.0.121" "C:\\apache-tomcat-9.0.121" "D:\\Tomcat\\apache-tomcat-9.0.121") do (
    if exist "%%~D\\bin\\catalina.bat" if not defined CATALINA_HOME set "CATALINA_HOME=%%~D"
)

rem 2) 找 JDK 8：按顺序取第一个带 javac.exe 的目录
for %%J in ("%USERPROFILE%\\jdk\\jdk8u504-b01" "C:\\Program Files\\Java\\jdk1.8.0_212" "C:\\Program Files\\Java\\jdk1.8.0_202" "C:\\Program Files\\Java\\jdk-8" "C:\\jdk1.8" "D:\\jdk1.8") do (
    if exist "%%~J\\bin\\javac.exe" if not defined JAVA_HOME set "JAVA_HOME=%%~J"
)

if not defined CATALINA_HOME (
    echo [X] 找不到 Tomcat 9，请把 Tomcat 解压到 D:\\apache-tomcat-9.0.121，
    echo     或修改本脚本里的 CATALINA_HOME
    pause
    exit /b 1
)
if not defined JAVA_HOME (
    echo [X] 找不到 JDK 8，请安装 JDK 8 后重试，
    echo     或修改本脚本里的 JAVA_HOME
    pause
    exit /b 1
)
echo       JDK    : %JAVA_HOME%
echo       Tomcat : %CATALINA_HOME%'''

raw = io.open(BAT, 'rb').read()
text = raw.decode('utf-8-sig', errors='replace')
if OLD in text:
    text = text.replace(OLD, NEW)
    io.open(BAT, 'w', encoding='utf-8', newline='\r\n').write(text)
    print('已改 启动系统.bat')
else:
    print('启动系统.bat 未匹配（可能已改过），跳过')

# ---------------- deploy/build_war.py ----------------
PY = os.path.join(ROOT, 'deploy', 'build_war.py')
src = io.open(PY, encoding='utf-8').read()

OLD_JAVA = "JAVA_HOME = os.environ.get('JAVA_HOME', r'C:\\Users\\Johnny\\jdk\\jdk8u504-b01')"
NEW_JAVA = r'''def _find_jdk8():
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


JAVA_HOME = _find_jdk8()'''

if OLD_JAVA in src:
    src = src.replace(OLD_JAVA, NEW_JAVA)
    print('build_war.py：JDK 自动探测已加入')
else:
    print('build_war.py：JDK 行未匹配，跳过')

OLD_TOMCAT = "TOMCAT = os.environ.get('TOMCAT_HOME', r'C:\\Users\\Johnny\\tomcat\\tomcat9')"
NEW_TOMCAT = (
    "TOMCAT = os.environ.get('TOMCAT_HOME') or next(\n"
    "    (p for p in (r'C:\\Users\\Johnny\\tomcat\\tomcat9',\n"
    "                 r'D:\\apache-tomcat-9.0.121',\n"
    "                 r'C:\\apache-tomcat-9.0.121',\n"
    "                 r'D:\\Tomcat\\apache-tomcat-9.0.121')\n"
    "     if os.path.isdir(p)), '')"
)
if OLD_TOMCAT in src:
    src = src.replace(OLD_TOMCAT, NEW_TOMCAT)
    print('build_war.py：Tomcat 自动探测已加入')

OLD_CHECK = "    javac = os.path.join(JAVA_HOME, 'bin', 'javac.exe')"
NEW_CHECK = (
    "    if not JAVA_HOME:\n"
    "        print('ERROR: 找不到 JDK 8，请设置 JAVA_HOME 指向 JDK 8 目录后重试')\n"
    "        return False\n"
    "    javac = os.path.join(JAVA_HOME, 'bin', 'javac.exe')"
)
if OLD_CHECK in src:
    src = src.replace(OLD_CHECK, NEW_CHECK, 1)
    print('build_war.py：找不到 JDK 时给出明确提示')

io.open(PY, 'w', encoding='utf-8', newline='\n').write(src)