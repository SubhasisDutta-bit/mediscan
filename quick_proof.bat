@echo off
cd c:\Users\dutta\Downloads\mediscan
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as TOTAL_USERS FROM user_account" > %temp%\q1.txt 2>&1
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as TOTAL_BMI_RECORDS FROM bmi_record" > %temp%\q2.txt 2>&1
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as TOTAL_ADDRESSES FROM address" > %temp%\q3.txt 2>&1

echo ============ PROOF OF DATA SEEDING ============
echo.
echo TOTAL USERS:
type %temp%\q1.txt | findstr /v "^\["
echo.
echo TOTAL BMI RECORDS:
type %temp%\q2.txt | findstr /v "^\["
echo.
echo TOTAL ADDRESSES:
type %temp%\q3.txt | findstr /v "^\["
