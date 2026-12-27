@echo off
chcp 65001 >nul
title 智慧图书系统 · 一键部署云端
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0部署到云端.ps1"
if errorlevel 1 pause
