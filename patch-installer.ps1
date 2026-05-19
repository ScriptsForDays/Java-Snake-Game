param(
    [string]$MsiPath = (Join-Path $PSScriptRoot "dist\Snake Game-1.0.2.msi"),
    [string]$ProductName = "Snake Game",
    [string]$ProductVersion = "1.0.2",
    [string]$Manufacturer = "Snake Game",
    [string]$RunCheckboxText = "Run Snake Game now"
)

$ErrorActionPreference = "Stop"

function Release-ComObject {
    param($ComObject)
    if ($null -ne $ComObject) {
        [System.Runtime.InteropServices.Marshal]::ReleaseComObject($ComObject) | Out-Null
    }
}

$resolved = Resolve-Path $MsiPath
Write-Host "Patching installer: $($resolved.Path)"

$tempMsi = Join-Path ([System.IO.Path]::GetTempPath()) ("snake-patch-{0}.msi" -f [guid]::NewGuid().ToString("N"))
Copy-Item -LiteralPath $resolved.Path -Destination $tempMsi -Force

$installer = New-Object -ComObject WindowsInstaller.Installer
$db = $installer.OpenDatabase($tempMsi, 1)

try {
    $launcherFileId = $null
    $fileView = $db.OpenView('SELECT `File`, `FileName` FROM `File`')
    $fileView.Execute()
    while ($true) {
        $fileRec = $fileView.Fetch()
        if ($null -eq $fileRec) { break }
        if ($fileRec.StringData(2) -match 'Snake Game\.exe') {
            $launcherFileId = $fileRec.StringData(1)
            break
        }
    }
    $fileView.Close()
    if ([string]::IsNullOrWhiteSpace($launcherFileId)) {
        throw "Could not find Snake Game.exe in MSI File table"
    }

    $launchTarget = "[#$launcherFileId]"

    function Invoke-MsiSql([string]$Sql) {
        $view = $db.OpenView($Sql)
        $view.Execute()
        $view.Close()
    }

    function Add-MsiProperty([string]$Name, [string]$Value) {
        $view = $db.OpenView('SELECT `Property`, `Value` FROM `Property`')
        $view.Execute()
        $rec = $installer.CreateRecord(2)
        $rec.StringData(1) = $Name
        $rec.StringData(2) = $Value
        $view.Modify(5, $rec)
        $view.Close()
    }

    Invoke-MsiSql "UPDATE ``Property`` SET ``Value``='$ProductName' WHERE ``Property``='ProductName'"
    Invoke-MsiSql "UPDATE ``Property`` SET ``Value``='$ProductVersion' WHERE ``Property``='ProductVersion'"
    Invoke-MsiSql "UPDATE ``Property`` SET ``Value``='$Manufacturer' WHERE ``Property``='Manufacturer'"

    $existingCheckbox = $false
    $checkView = $db.OpenView("SELECT ``Value`` FROM ``Property`` WHERE ``Property``='WIXUI_EXITDIALOGOPTIONALCHECKBOX'")
    $checkView.Execute()
    if ($checkView.Fetch()) { $existingCheckbox = $true }
    $checkView.Close()
    if (-not $existingCheckbox) {
        Add-MsiProperty "WIXUI_EXITDIALOGOPTIONALCHECKBOX" "1"
        Add-MsiProperty "WIXUI_EXITDIALOGOPTIONALCHECKBOXTEXT" $RunCheckboxText
    } else {
        Invoke-MsiSql "UPDATE ``Property`` SET ``Value``='1' WHERE ``Property``='WIXUI_EXITDIALOGOPTIONALCHECKBOX'"
        Invoke-MsiSql "UPDATE ``Property`` SET ``Value``='$RunCheckboxText' WHERE ``Property``='WIXUI_EXITDIALOGOPTIONALCHECKBOXTEXT'"
    }

    $secureView = $db.OpenView("SELECT ``Value`` FROM ``Property`` WHERE ``Property``='SecureCustomProperties'")
    $secureView.Execute()
    $secureRec = $secureView.Fetch()
    $secure = if ($secureRec) { $secureRec.StringData(1) } else { "" }
    $secureView.Close()
    foreach ($name in @("WIXUI_EXITDIALOGOPTIONALCHECKBOX")) {
        if ($secure -notmatch "(^|;)$([regex]::Escape($name))($|;)") {
            $secure = if ([string]::IsNullOrWhiteSpace($secure)) { $name } else { "$secure;$name" }
        }
    }
    if ($secure -match "(^|;)WixShellExecTarget($|;)") {
        $secure = ($secure -split ';' | Where-Object { $_ -ne 'WixShellExecTarget' }) -join ';'
    }
    Invoke-MsiSql "UPDATE ``Property`` SET ``Value``='$($secure.Replace("'", "''"))' WHERE ``Property``='SecureCustomProperties'"

    $launchActionName = "LaunchSnakeGame"
    $launchActionType = "210" # Type 18 (exe from File table) + async + continue
    Write-Host "Launch action: $launchActionName (file $launcherFileId)"

    foreach ($legacyAction in @("WixShellExec")) {
        $legacyCheck = $db.OpenView("SELECT ``Action`` FROM ``CustomAction`` WHERE ``Action``='$legacyAction'")
        $legacyCheck.Execute()
        if ($legacyCheck.Fetch()) {
            Invoke-MsiSql "DELETE FROM ``CustomAction`` WHERE ``Action``='$legacyAction'"
        }
        $legacyCheck.Close()
    }

    $launchActionExists = $false
    $launchCheck = $db.OpenView("SELECT ``Action`` FROM ``CustomAction`` WHERE ``Action``='$launchActionName'")
    $launchCheck.Execute()
    if ($launchCheck.Fetch()) { $launchActionExists = $true }
    $launchCheck.Close()

    if (-not $launchActionExists) {
        $actionView = $db.OpenView('SELECT `Action`, `Type`, `Source`, `Target` FROM `CustomAction`')
        $actionView.Execute()
        $actionRec = $installer.CreateRecord(4)
        $actionRec.StringData(1) = $launchActionName
        $actionRec.StringData(2) = $launchActionType
        $actionRec.StringData(3) = $launcherFileId
        $actionRec.StringData(4) = ""
        $actionView.Modify(5, $actionRec)
        $actionView.Close()
    } else {
        Invoke-MsiSql "UPDATE ``CustomAction`` SET ``Type``=$launchActionType, ``Source``='$launcherFileId', ``Target``='' WHERE ``Action``='$launchActionName'"
    }

    $doActionExists = $false
    $eventCheck = $db.OpenView("SELECT ``Event`` FROM ``ControlEvent`` WHERE ``Dialog_``='ExitDialog' AND ``Control_``='Finish' AND ``Event``='DoAction'")
    $eventCheck.Execute()
    if ($eventCheck.Fetch()) { $doActionExists = $true }
    $eventCheck.Close()
    if (-not $doActionExists) {
        $eventView = $db.OpenView('SELECT `Dialog_`, `Control_`, `Event`, `Argument`, `Condition`, `Ordering` FROM `ControlEvent`')
        $eventView.Execute()
        $eventRec = $installer.CreateRecord(6)
        $eventRec.StringData(1) = "ExitDialog"
        $eventRec.StringData(2) = "Finish"
        $eventRec.StringData(3) = "DoAction"
        $eventRec.StringData(4) = $launchActionName
        $eventRec.StringData(5) = "WIXUI_EXITDIALOGOPTIONALCHECKBOX = 1"
        $eventRec.StringData(6) = "1"
        $eventView.Modify(5, $eventRec)
        $eventView.Close()
    } else {
        Invoke-MsiSql "UPDATE ``ControlEvent`` SET ``Argument``='$launchActionName', ``Condition``='WIXUI_EXITDIALOGOPTIONALCHECKBOX = 1', ``Ordering``=1 WHERE ``Dialog_``='ExitDialog' AND ``Control_``='Finish' AND ``Event``='DoAction'"
    }

    Invoke-MsiSql "UPDATE ``ControlEvent`` SET ``Ordering``=2 WHERE ``Dialog_``='ExitDialog' AND ``Control_``='Finish' AND ``Event``='EndDialog'"
    Invoke-MsiSql "UPDATE ``Control`` SET ``Attributes``=3, ``X``=135, ``Y``=190, ``Width``=220, ``Height``=17 WHERE ``Dialog_``='ExitDialog' AND ``Control``='OptionalCheckBox'"

    $db.Commit()
}
finally {
    Release-ComObject $db
    Release-ComObject $installer
    [System.GC]::Collect()
    [System.GC]::WaitForPendingFinalizers()
    Start-Sleep -Milliseconds 300
}

Copy-Item -LiteralPath $tempMsi -Destination $resolved.Path -Force
Remove-Item -LiteralPath $tempMsi -Force -ErrorAction SilentlyContinue

Write-Host "Patched: checkbox layout, launch action, and secure properties"
