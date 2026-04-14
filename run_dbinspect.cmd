@echo off
set MAVEN_REPO=%USERPROFILE%\.m2\repository
set CP=target\classes;lib/*;%MAVEN_REPO%\com\mysql\mysql-connector-j\8.2.0\mysql-connector-j-8.2.0.jar;%MAVEN_REPO%\com\h2database\h2\2.2.220\h2-2.2.220.jar;%MAVEN_REPO%\org\apache\pdfbox\pdfbox\3.0.4\pdfbox-3.0.4.jar;%MAVEN_REPO%\com\formdev\flatlaf\3.3\flatlaf-3.3.jar;%MAVEN_REPO%\net\sourceforge\tess4j\tess4j\5.9.0\tess4j-5.9.0.jar;%MAVEN_REPO%\net\coobird\thumbnailator\0.4.20\thumbnailator-0.4.20.jar
echo Running DbInspect (report)...
"%ProgramFiles%\Java\jdk-24\bin\java.exe" -cp "%CP%" com.mediscan.tools.DbInspect
pause
