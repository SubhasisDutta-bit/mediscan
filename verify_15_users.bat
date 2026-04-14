@echo off
del /q data\mediscan.mv.db data\mediscan.trace.db 2>nul
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --seed-demo --users 15 --days 30 --records 10 --domain mediscan.local
echo.
echo ===== USER COUNT =====
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as user_count FROM user_account"
echo.
echo ===== BMI COUNT =====
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as bmi_count FROM bmi_record"
echo.
echo ===== ADDRESS COUNT =====
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as address_count FROM address"
