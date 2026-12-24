@echo off
taskkill /F /FI "WINDOWTITLE eq pf-account-app*" >nul 2>&1
taskkill /F /FI "WINDOWTITLE eq pf-mysql*" >nul 2>&1
taskkill /F /FI "WINDOWTITLE eq pf-redis*" >nul 2>&1
taskkill /F /IM kubectl.exe >nul 2>&1
echo 已全部停止
pause
