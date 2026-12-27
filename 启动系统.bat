@echo off
chcp 65001 >nul
title 智慧图书借阅与信用管理系统

rem 默认用 Johnny 那台机器的路径；换电脑时自动回落到本机环境
set "CATALINA_HOME="
set "JAVA_HOME="

rem 1) 找 Tomcat 9：按顺序取第一个存在 catalina.bat 的目录
for %%D in ("%USERPROFILE%\tomcat\tomcat9" "D:\apache-tomcat-9.0.121" "C:\apache-tomcat-9.0.121" "D:\Tomcat\apache-tomcat-9.0.121") do (
    if exist "%%~D\bin\catalina.bat" if not defined CATALINA_HOME set "CATALINA_HOME=%%~D"
)

rem 2) 找 JDK 8：按顺序取第一个带 javac.exe 的目录
for %%J in ("%USERPROFILE%\jdk\jdk8u504-b01" "C:\Program Files\Java\jdk1.8.0_212" "C:\Program Files\Java\jdk1.8.0_202" "C:\Program Files\Java\jdk-8" "C:\jdk1.8" "D:\jdk1.8") do (
    if exist "%%~J\bin\javac.exe" if not defined JAVA_HOME set "JAVA_HOME=%%~J"
)

if not defined CATALINA_HOME (
    echo [X] 找不到 Tomcat 9，请把 Tomcat 解压到 D:\apache-tomcat-9.0.121，或修改本脚本里的 CATALINA_HOME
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
echo.
echo ================================================
echo   智慧图书借阅与信用管理系统
echo ================================================
echo.

echo [1/3] 检查 8080 端口是否被占用...
netstat -ano | findstr ":8080" | findstr "LISTENING" >nul
if %errorlevel%==0 (
    echo      8080 已被占用，尝试停止旧的 Tomcat...
    call "%CATALINA_HOME%\bin\shutdown.bat" >nul 2>&1
    timeout /t 3 /nobreak >nul
)

echo [2/3] 启动 Tomcat 9...
start "Tomcat 9 - smart-library" /min "%CATALINA_HOME%\bin\catalina.bat" run

echo [3/3] 等待服务就绪...
timeout /t 15 /nobreak >nul

echo.
echo   请在浏览器打开：
echo     http://localhost:8080/smart-library/
echo.
echo   读者账号：R20250001 ~ R20250005   密码：123456
echo   管理员  ：admin                   密码：admin123
echo.
echo   关闭本窗口不会停止 Tomcat，停止请运行 停止系统.bat
echo.
pause
