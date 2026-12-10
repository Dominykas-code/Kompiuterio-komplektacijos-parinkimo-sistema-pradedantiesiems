@echo off
setlocal
cd /d "%~dp0"
where py >nul 2>nul
if errorlevel 1 (
  python tests\test_stage3.py
) else (
  py -3 tests\test_stage3.py
)
if errorlevel 1 exit /b 1
