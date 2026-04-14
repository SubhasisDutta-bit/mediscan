@echo off
cd /d c:\Users\dutta\Downloads\mediscan
echo Testing DbInspect with fixed H2 connection...
echo.
if exist data\mediscan.mv.db del data\mediscan.mv.db
if exist data\mediscan.trace.db del data\mediscan.trace.db
echo.
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\com\mysql\mysql-connector-j\8.2.0\mysql-connector-j-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --seed-demo --users 2 --days 10 --records 5 --domain mediscan.local
