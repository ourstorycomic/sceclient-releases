@echo off
echo Trying to overwrite...
set "retry=0"
:loop
timeout /t 1 /nobreak > nul
copy /Y null.txt locktest.txt > nul
if %errorlevel% equ 0 goto success
set /a retry+=1
if %retry% geq 5 goto fail
goto loop
:success
echo Success!
exit
:fail
echo Failed!
exit
