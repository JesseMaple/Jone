@echo off
rem Jone CLI launcher. Keeps this file ASCII-only for cmd.exe.
setlocal
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0jone.ps1" %*
exit /b %errorlevel%