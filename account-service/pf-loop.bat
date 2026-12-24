@echo off
title pf-%1
:loop
kubectl port-forward deploy/%1 %2
timeout /t 3 /nobreak >nul
goto loop
