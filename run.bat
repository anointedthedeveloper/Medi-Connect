@echo off
rem Runs MediConnect without Eclipse. Start MySQL in XAMPP first.
set JDK=C:\Program Files\Java\jdk-27.0.1.0.3\bin
set FX=C:\Users\anoin\JavaFX\javafx-sdk-27.0.1.1\lib
set CP=out;lib\mysql-connector-j-26.10.0.jar
cd /d "%~dp0"
if exist out rmdir /s /q out
"%JDK%\javac" -d out --module-path "%FX%" --add-modules javafx.controls -cp "%CP%" src\application\*.java || goto :eof
copy /y src\application\*.css out\application\ >nul
copy /y src\application\*.sql out\application\ >nul
if exist src\application\slides xcopy /e /i /y /q src\application\slides out\application\slides >nul
"%JDK%\java" --module-path "%FX%" --add-modules javafx.controls --enable-native-access=javafx.graphics -cp "%CP%" application.Main
