@echo off
setlocal
cd /d "%~dp0"
where javac >nul 2>nul
if errorlevel 1 (
  echo KLAIDA: Nerastas Java JDK. Irenkite JDK 21 ir patikrinkite PATH.
  pause
  exit /b 1
)
if not exist out mkdir out
javac -encoding UTF-8 --add-modules jdk.httpserver -d out src\*.java tests\Tests.java
if errorlevel 1 (
  echo KLAIDA: Nepavyko sukompiliuoti testu.
  pause
  exit /b 1
)
java --add-modules jdk.httpserver -cp out Tests
if errorlevel 1 (
  echo TESTAI NEPRAEJO.
  pause
  exit /b 1
)
pause
