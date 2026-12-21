# Builds the Windows app with jpackage (part of JDK 21+). Run in PowerShell from this folder:
#   .\build-app.ps1            -> builds, installs to %LOCALAPPDATA%\Programs\SoloGrinding, adds Desktop + Start menu icons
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
if ($Installer) { Write-Host "Done: target\dist"; exit }

# Install for this user and add Desktop + Start menu shortcuts: double-click to open the app.
if (Get-Process SoloGrinding -ErrorAction SilentlyContinue) { throw "Solo Grinding is running: Quit it from the tray icon, then run this again." }
$app = Join-Path $env:LOCALAPPDATA "Programs\SoloGrinding"
Remove-Item -Recurse -Force $app -ErrorAction SilentlyContinue # only the program; your data stays in %APPDATA%\SoloGrinding
Copy-Item -Recurse target\dist\SoloGrinding $app -ErrorAction Stop
# Icon file named after its contents: a new icon gets a new name, so Windows can't show an old cached one
$ico = "$app\icon-" + (Get-FileHash src\main\webapp\favicon.ico).Hash.Substring(0, 8) + ".ico"
Copy-Item src\main\webapp\favicon.ico $ico
$shell = New-Object -ComObject WScript.Shell
foreach ($dir in [Environment]::GetFolderPath("Desktop"), [Environment]::GetFolderPath("Programs")) {
    $link = $shell.CreateShortcut((Join-Path $dir "Solo Grinding.lnk"))
    $link.TargetPath = Join-Path $app "SoloGrinding.exe"
    $link.WorkingDirectory = $app
    $link.IconLocation = "$ico,0"
    $link.Save()
}
Write-Host "Installed to $app. Double-click 'Solo Grinding' on your Desktop or in the Start menu."
