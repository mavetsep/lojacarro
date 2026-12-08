@echo off
rem Atalho: executa o status.ps1 desta pasta (sem precisar mudar a politica de execucao do Windows).
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0status.ps1" %*
if /i "%~1"=="" pause
