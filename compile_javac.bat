@echo off
cd /d c:\Users\dutta\Downloads\mediscan
echo Collecting source files...
dir /s /b src\main\java\*.java > target\sources_javac.txt
echo.
echo Compiling with javac...
javac --release 24 -encoding UTF-8 -cp "lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\com\mysql\mysql-connector-j\8.2.0\mysql-connector-j-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" -d target\classes @target\sources_javac.txt
if %ERRORLEVEL% EQU 0 (
    echo.
    echo Compilation successful!
) else (
    echo.
    echo Compilation failed with errors.
)
