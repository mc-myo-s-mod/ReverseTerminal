@echo off
powershell -ExecutionPolicy Bypass -File "%~dp0preview.ps1"
if errorlevel 1 pause
