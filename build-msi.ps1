# Build Snake Game MSI with shortcut checkboxes and "Run now" exit dialog.
Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

$appVersion = "1.0.2"
$appName = "Snake Game"
$inputDir = "dist\jpackage-input"
$msiOut = "dist\$appName-$appVersion.msi"

Write-Host "Building JAR..."
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw "Maven (mvn) not found on PATH. Install Maven and Java 21, then try again."
}
mvn -q package
Copy-Item -Force "target\snake-game-1.0-SNAPSHOT.jar" "target\snake-game.jar"
Copy-Item -Force "target\snake-game.jar" "dist\snake-game.jar"

Remove-Item -Recurse -Force $inputDir -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Path $inputDir -Force | Out-Null
Copy-Item -Force "target\snake-game.jar" "$inputDir\snake-game.jar"

$localWix = Join-Path $PWD "wix311-binaries"
if (Test-Path $localWix) {
    $env:PATH = "$localWix;$env:PATH"
}

Write-Host "Building MSI..."
jpackage `
    --type msi `
    --name $appName `
    --app-version $appVersion `
    --vendor $appName `
    --input $inputDir `
    --main-jar snake-game.jar `
    --main-class snake.RunSnake `
    --dest dist `
    --icon "images\titlebarico\snake_icon.ico" `
    --win-shortcut `
    --win-menu `
    --win-shortcut-prompt `
    --win-dir-chooser `
    --win-menu-group $appName `
    --license-file "installer-resources\license.rtf" `
    --resource-dir "installer-resources"

Write-Host "Patching installer metadata and run-now checkbox..."
& "$PSScriptRoot\patch-installer.ps1" -MsiPath $msiOut

Write-Host "Done: $msiOut"
