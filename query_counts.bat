@echo off
cd /d c:\Users\dutta\Downloads\mediscan
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as total_users FROM user_account"
echo.
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as bmi_records FROM bmi_record"
echo.
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as addresses FROM address"
