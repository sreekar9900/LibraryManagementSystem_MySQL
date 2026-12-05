@echo off
REM One-time: copies the CSV data in the "data" folder into the MySQL database from db.properties.
REM The database must be empty. Usage: migrate_csv_to_mysql.bat   (or give another folder: migrate_csv_to_mysql.bat sample_data)
cd /d "%~dp0"
if not exist bin mkdir bin
javac -cp "lib\*" -d bin src\*.java
if errorlevel 1 (
    pause
    exit /b 1
)
java -cp "bin;lib\*" MigrateCsvToMySql %*
pause
