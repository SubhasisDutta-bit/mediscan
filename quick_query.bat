@echo off
cd /d c:\Users\dutta\Downloads\mediscan

REM Set classpath with H2
set CLASSPATH=target\classes;lib\*
for /f "tokens=*" %%a in ('dir /b %USERPROFILE%\.m2\repository\com\h2database\h2\*') do set CLASSPATH=!CLASSPATH!;%USERPROFILE%\.m2\repository\com\h2database\h2\%%a
for /f "tokens=*" %%a in ('dir /b %USERPROFILE%\.m2\repository\mysql\mysql-connector-java\*') do set CLASSPATH=!CLASSPATH!;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\%%a
for /f "tokens=*" %%a in ('dir /b %USERPROFILE%\.m2\repository\org\postgresql\postgresql\*') do set CLASSPATH=!CLASSPATH!;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\%%a

echo CLASSPATH=%CLASSPATH%
echo.

java -cp "%CLASSPATH%" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as total_users FROM user_account" 2>&1 | findstr /v "^\["
echo.
java -cp "%CLASSPATH%" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as bmi_records FROM bmi_record" 2>&1 | findstr /v "^\["
echo.
java -cp "%CLASSPATH%" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as addresses FROM address" 2>&1 | findstr /v "^\["
