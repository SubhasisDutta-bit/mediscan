# Setup PDFBox for PDF processing
Write-Host "Setting up PDFBox for PDF processing..." -ForegroundColor Green

# Create lib directory if it doesn't exist
if (!(Test-Path "lib")) {
    New-Item -ItemType Directory -Name "lib"
    Write-Host "Created lib directory" -ForegroundColor Yellow
}

# Download PDFBox JAR files
$jars = @(
    @{Url="https://repo1.maven.org/maven2/org/apache/pdfbox/pdfbox/3.0.4/pdfbox-3.0.4.jar"; File="pdfbox-3.0.4.jar"},
    @{Url="https://repo1.maven.org/maven2/org/apache/pdfbox/pdfbox-tools/3.0.4/pdfbox-tools-3.0.4.jar"; File="pdfbox-tools-3.0.4.jar"},
    @{Url="https://repo1.maven.org/maven2/org/apache/pdfbox/fontbox/3.0.4/fontbox-3.0.4.jar"; File="fontbox-3.0.4.jar"},
    @{Url="https://repo1.maven.org/maven2/commons-logging/commons-logging/1.2/commons-logging-1.2.jar"; File="commons-logging-1.2.jar"}
)

foreach ($jar in $jars) {
    $filePath = "lib\$($jar.File)"
    if (!(Test-Path $filePath)) {
        Write-Host "Downloading $($jar.File)..." -ForegroundColor Yellow
        try {
            Invoke-WebRequest -Uri $jar.Url -OutFile $filePath
            Write-Host "Downloaded $($jar.File)" -ForegroundColor Green
        } catch {
            Write-Host "Failed to download $($jar.File): $($_.Exception.Message)" -ForegroundColor Red
        }
    } else {
        Write-Host "$($jar.File) already exists" -ForegroundColor Cyan
    }
}

Write-Host "PDFBox setup complete!" -ForegroundColor Green
Write-Host "You can now run the application with: java -cp `"target/classes;lib/*`" com.mediscan.App" -ForegroundColor Cyan
