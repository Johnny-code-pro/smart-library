@echo off
chcp 65001 >nul
title 停止智慧图书系统
echo 正在停止 Tomcat...
set JAVA_HOME=C:\Users\Johnny\jdk\jdk8u504-b01
set CATALINA_HOME=C:\Users\Johnny\tomcat\tomcat9
call "%CATALINA_HOME%\bin\shutdown.bat" >nul 2>&1
timeout /t 3 /nobreak >nul
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":8080" ^| findstr "LISTENING"') do (
    taskkill /PID %%a /F >nul 2>&1
)
echo 已停止。
timeout /t 2 /nobreak >nul
