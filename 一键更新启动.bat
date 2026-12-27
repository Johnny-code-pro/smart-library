@echo off
chcp 65001 >nul
title 智慧图书借阅系统 · 更新并启动
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0一键更新启动.ps1"
if errorlevel 1 pause
