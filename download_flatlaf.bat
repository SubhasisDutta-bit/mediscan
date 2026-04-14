@echo off
cd /d c:\Users\dutta\Downloads\mediscan
echo Downloading FlatLaf dependencies...
powershell -NoProfile -Command ^
  "(New-Object System.Net.WebClient).DownloadFile('https://repo1.maven.org/maven2/com/formdev/flatlaf/3.3/flatlaf-3.3.jar', 'lib\flatlaf-3.3.jar'); Write-Host 'Downloaded flatlaf-3.3.jar'"
powershell -NoProfile -Command ^
  "(New-Object System.Net.WebClient).DownloadFile('https://repo1.maven.org/maven2/com/formdev/flatlaf-extras/3.3/flatlaf-extras-3.3.jar', 'lib\flatlaf-extras-3.3.jar'); Write-Host 'Downloaded flatlaf-extras-3.3.jar'"
echo.
echo Verifying JARs...
dir /b lib\flatlaf*.jar
