# MediScan Application Launcher
Write-Host "Starting MediScan Application..." -ForegroundColor Green

# Use Maven to ensure all dependencies and classpaths are correct
mvn clean compile exec:exec

if ($LASTEXITCODE -ne 0) {
    Write-Host "Application exited or failed!" -ForegroundColor Red
} else {
    Write-Host "Application finished." -ForegroundColor Cyan
}

Read-Host "Press Enter to continue"
