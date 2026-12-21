# Builds the Windows app with jpackage (part of JDK 21+). Run in PowerShell from this folder:
#   .\build-app.ps1            -> target\dist\SoloGrinding\SoloGrinding.exe (a folder you can copy anywhere)
#   .\build-app.ps1 -Installer -> target\dist\SoloGrinding-1.0.exe installer (needs the WiX Toolset installed)
param([switch]$Installer)

if (-not $env:JAVA_HOME) { $env:JAVA_HOME = (Get-ChildItem "C:\Program Files\Java" -Directory -Filter "jdk-*" | Sort-Object Name | Select-Object -Last 1).FullName }
$jpackage = Join-Path $env:JAVA_HOME "bin\jpackage.exe"
if (-not (Test-Path $jpackage)) { throw "jpackage not found. Install a JDK 21+ and set JAVA_HOME." }

.\mvnw.cmd -q -B package
if ($LASTEXITCODE -ne 0) { throw "Maven build failed" }

# jpackage copies this folder into the app: the code, its libraries and the web pages.
$in = "target\app-input"
Remove-Item -Recurse -Force $in, "target\dist" -ErrorAction SilentlyContinue
New-Item -ItemType Directory $in | Out-Null
Copy-Item target\solo-grinding.jar, target\dependency\*.jar $in -ErrorAction Stop
Copy-Item -Recurse src\main\webapp "$in\webapp" -ErrorAction Stop

$common = @("--name", "SoloGrinding", "--app-version", "1.0", "--input", $in, "--main-jar", "solo-grinding.jar",
            "--main-class", "server.WebLauncher", "--icon", "src\main\webapp\favicon.ico", "--dest", "target\dist")
if ($Installer) {
    & $jpackage --type exe @common --win-per-user-install --win-shortcut --win-menu
} else {
    & $jpackage --type app-image @common
}
if ($LASTEXITCODE -ne 0) { throw "jpackage failed" }
Write-Host "Done: target\dist"
