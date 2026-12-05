@echo off
REM Compiles and runs the console version of the Library Management System.
REM Uses MySQL when db.properties exists (and lib\mysql-connector-j-*.jar is present).
REM To use the CSV files instead:  run.bat --csv
cd /d "%~dp0"
if not exist bin mkdir bin
javac -cp "lib\*" -d bin src\*.java
if errorlevel 1 (
    echo.
    echo Compilation failed. See the errors above.
    pause
    exit /b 1
)
java -cp "bin;lib\*" LibraryManagementSystem %*
pause
