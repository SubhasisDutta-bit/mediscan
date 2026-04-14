@echo off
cd /d c:\Users\dutta\Downloads\mediscan

echo ======================== PROOF OF DATA SEEDING ========================
echo.
echo ===== USER COUNT =====
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as TOTAL_USERS FROM user_account"

echo.
echo ===== BMI RECORDS COUNT =====
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as TOTAL_BMI_RECORDS FROM bmi_record"

echo.
echo ===== ADDRESS RECORDS COUNT =====
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT COUNT(*) as TOTAL_ADDRESSES FROM address"

echo.
echo ===== BMI DETAILS SAMPLE (first 3 users with BMI data) =====
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT um.full_name, COUNT(br.id) as bmi_count, MIN(br.bmi) as min_bmi, MAX(br.bmi) as max_bmi, AVG(br.bmi) as avg_bmi FROM user_member um LEFT JOIN bmi_record br ON um.id = br.member_id GROUP BY um.id, um.full_name LIMIT 3"

echo.
echo ===== ADDRESS DETAILS SAMPLE (first 3 users with addresses) =====
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT a.address_id, a.street1, a.city, a.state, a.country FROM address a LIMIT 3"

echo.
echo ===== VERIFICATION: BMI per User =====
java -cp "target\classes;lib\*;%USERPROFILE%\.m2\repository\com\h2database\h2\2.2.220\h2-2.2.220.jar;%USERPROFILE%\.m2\repository\mysql\mysql-connector-java\8.2.0\mysql-connector-java-8.2.0.jar;%USERPROFILE%\.m2\repository\org\postgresql\postgresql\42.7.8\postgresql-42.7.8.jar" com.mediscan.tools.DbInspect --query "SELECT um.full_name, COUNT(br.id) as bmi_records FROM user_member um LEFT JOIN bmi_record br ON um.id = br.member_id GROUP BY um.id, um.full_name ORDER BY um.full_name"

echo.
echo ==========================================================================
