# -*- coding: utf-8 -*-
"""启动系统.bat：把写死的 JDK/Tomcat 换成按顺序探测（CRLF 安全替换）。"""
import io
import re

BAT = r'C:\Users\Johnny\IdeaProjects\smart-library\启动系统.bat'

text = io.open(BAT, 'rb').read().decode('utf-8-sig', errors='replace')

start_marker = 'if exist "C:\\Users\\Johnny\\tomcat\\tomcat9\\bin\\catalina.bat" ('
i = text.find(start_marker)
if i < 0:
    print('未找到旧片段，可能已改过')
    raise SystemExit(0)

# 找到这个 if (...) else (...) 块结束：从 i 起匹配配对的括号
depth = 0
j = i
while j < len(text):
    ch = text[j]
    if ch == '(':
        depth += 1
    elif ch == ')':
        depth -= 1
        if depth == 0:
            j += 1
            break
    j += 1
old_block = text[i:j]

new_block = '''set "CATALINA_HOME="
set "JAVA_HOME="

rem 1) 找 Tomcat 9：按顺序取第一个存在 catalina.bat 的目录
for %%D in ("%USERPROFILE%\\tomcat\\tomcat9" "D:\\apache-tomcat-9.0.121" "C:\\apache-tomcat-9.0.121" "D:\\Tomcat\\apache-tomcat-9.0.121") do (
    if exist "%%~D\\bin\\catalina.bat" if not defined CATALINA_HOME set "CATALINA_HOME=%%~D"
)

rem 2) 找 JDK 8：按顺序取第一个带 javac.exe 的目录
for %%J in ("%USERPROFILE%\\jdk\\jdk8u504-b01" "C:\\Program Files\\Java\\jdk1.8.0_212" "C:\\Program Files\\Java\\jdk1.8.0_202" "C:\\Program Files\\Java\\jdk-8" "C:\\jdk1.8" "D:\\jdk1.8") do (
    if exist "%%~J\\bin\\javac.exe" if not defined JAVA_HOME set "JAVA_HOME=%%~J"
)

if not defined CATALINA_HOME (
    echo [X] 找不到 Tomcat 9，请把 Tomcat 解压到 D:\\apache-tomcat-9.0.121，或修改本脚本里的 CATALINA_HOME
    pause
    exit /b 1
)
if not defined JAVA_HOME (
    echo [X] 找不到 JDK 8，请安装 JDK 8 后重试，或修改本脚本里的 JAVA_HOME
    pause
    exit /b 1
)
echo       JDK    : %JAVA_HOME%
echo       Tomcat : %CATALINA_HOME%
'''

text = text[:i] + new_block.replace('\n', '\r\n') + text[j:]
io.open(BAT, 'w', encoding='utf-8', newline='').write(text)
print('已改 启动系统.bat（探测 JDK/Tomcat）')