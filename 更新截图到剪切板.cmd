@echo off
setlocal
chcp 65001 >nul
title Screenshot and Copy
where.exe py.exe >nul 2>&1
if errorlevel 1 (
    python.exe -X utf8 "%~dp0deploy\update.py" %*
) else (
    py.exe -3 -X utf8 "%~dp0deploy\update.py" %*
)
set "result=%errorlevel%"
if not "%result%"=="0" (
    echo 请查看上方错误。需要 Python 3.11 或更新版本。
    pause
) else (
    timeout /t 5 /nobreak >nul 2>nul
)
exit /b %result%
