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
javac -encoding UTF-8 --add-modules jdk.httpserver -d out src\*.java
if errorlevel 1 (
  echo KLAIDA: Nepavyko sukompiliuoti programos.
  pause
  exit /b 1
)
echo.
echo === PCBuilder ===
echo Atsidarys naršykle: http://localhost:8081
echo Jei neatsidaro, iveskite si adresa i Chrome.
echo Uzdarykite si langa, kai baigsite naudotis svetaine.
echo.
java --add-modules jdk.httpserver -cp out Main
pause
