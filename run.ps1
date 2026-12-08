$jdk25 = "C:\Program Files\Eclipse Adoptium\jdk-25.0.2.10-hotspot"
if (Test-Path $jdk25) {
    $env:JAVA_HOME = $jdk25
    $env:PATH = "$jdk25\bin;$env:PATH"
}
Write-Host "Starting JPoE - The Twilight Strand with:" -ForegroundColor Yellow
java -version
mvn compile exec:exec
