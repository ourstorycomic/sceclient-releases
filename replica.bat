@echo off
set "retry=0"
:loop
timeout /t 1 /nobreak > nul
copy /Y "dummy_new.jar" "dummy_old.jar" > nul
if %errorlevel% equ 0 goto success
set /a retry+=1
if %retry% geq 30 goto fail
goto loop
:success
del "dummy_new.jar"
:fail
del "%~f0"
