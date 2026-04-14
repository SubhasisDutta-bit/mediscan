@echo off
echo Setting up PDFBox for PDF processing...

REM Create lib directory if it doesn't exist
if not exist "lib" mkdir lib

REM Download PDFBox JAR file
echo Downloading PDFBox JAR file...
powershell -Command "Invoke-WebRequest -Uri 'https://repo1.maven.org/maven2/org/apache/pdfbox/pdfbox/3.0.4/pdfbox-3.0.4.jar' -OutFile 'lib/pdfbox-3.0.4.jar'"

REM Download PDFBox Tools JAR file
echo Downloading PDFBox Tools JAR file...
powershell -Command "Invoke-WebRequest -Uri 'https://repo1.maven.org/maven2/org/apache/pdfbox/pdfbox-tools/3.0.4/pdfbox-tools-3.0.4.jar' -OutFile 'lib/pdfbox-tools-3.0.4.jar'"

REM Download FontBox JAR file
echo Downloading FontBox JAR file...
powershell -Command "Invoke-WebRequest -Uri 'https://repo1.maven.org/maven2/org/apache/pdfbox/fontbox/3.0.4/fontbox-3.0.4.jar' -OutFile 'lib/fontbox-3.0.4.jar'"

REM Download Commons Logging JAR file
echo Downloading Commons Logging JAR file...
powershell -Command "Invoke-WebRequest -Uri 'https://repo1.maven.org/maven2/commons-logging/commons-logging/1.2/commons-logging-1.2.jar' -OutFile 'lib/commons-logging-1.2.jar'"

echo PDFBox setup complete!
echo You can now run the application with: java -cp "target/classes;lib/*" com.mediscan.App
