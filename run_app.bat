@echo off
echo Starting MediScan Application...

REM Using Maven for reliable compilation and execution to avoid classpath issues
call mvn clean compile exec:exec

pause
