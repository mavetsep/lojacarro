@echo off
rem Atalho: executa o iniciar.ps1 desta pasta (sem precisar mudar a politica de execucao do Windows).
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0iniciar.ps1" %*
if /i "%~1"=="" pause
