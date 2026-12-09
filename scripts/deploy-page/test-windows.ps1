# Checks the "Send code to the robot" page on Windows the way Android Studio runs it
# (gradlew.bat :robot:deployPage, no Java on the PATH), with a pretend Control Hub. CI runs this.
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path "$PSScriptRoot\..\..").Path
Set-Location $root
$PSDefaultParameterValues['Invoke-RestMethod:TimeoutSec'] = 60

function Start-Page {
    # A new log each time: the browser can keep the last one open
    $script:log = "$env:TEMP\deploy-page-$(Get-Random).log"
    Start-Process cmd -ArgumentList '/c', ".\gradlew.bat --console=plain :robot:deployPage > `"$log`" 2>&1" -WindowStyle Hidden | Out-Null
}
function Wait-Page($port) {
    $end = (Get-Date).AddMinutes(5)
    while ((Get-Date) -lt $end) {
        try { return Invoke-RestMethod "http://localhost:$port/api/status" } catch { Start-Sleep 1 }
    }
    Get-Content $log
    throw "The page didn't start on port $port"
}
function Send-Code($port) {
    Invoke-RestMethod "http://localhost:$port/api/deploy" -Method Post | Out-Null
    $end = (Get-Date).AddMinutes(10)
    while ((Get-Date) -lt $end) {
        $job = (Invoke-RestMethod "http://localhost:$port/api/status").job
        if ($job.state -ne 'running') { return $job }
        Start-Sleep 1
    }
    throw "Sending never finished: $($job.log)"
}
function Check($ok, $what) {
    if (-not $ok) { throw "FAILED: $what" }
    Write-Host "ok: $what"
}

# Only Java's folder is known to Gradle, like in Android Studio
$env:Path = ($env:Path -split ';' | Where-Object { $_ -and -not (Test-Path (Join-Path $_ 'java.exe')) -and -not (Test-Path (Join-Path $_ 'adb.exe')) }) -join ';'
Check (-not (Get-Command java, adb -ErrorAction SilentlyContinue)) 'java and adb are not on the PATH'

# Something else, like another robot's page, already has port 8770
$other = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 8770)
$other.Start()

# 1. The real adb, with nothing plugged in
Start-Page
$status = Wait-Page 8771
Check ($status.robot.problem -eq '' -and -not $status.robot.usb) "the Android SDK's adb runs, and finds no robot"
$other.Stop()
Get-NetTCPConnection -LocalPort 8771 -State Listen | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }

# 2. A pretend Control Hub
$env:DEPLOY_ADB = "$env:TEMP\pretend-adb.cmd"
$calls = "$env:TEMP\pretend-adb.log"
Set-Content $calls ''
Set-Content $env:DEPLOY_ADB "@echo off`r`necho %*>>`"$calls`"`r`nif `"%1`"==`"devices`" (`r`n  echo List of devices attached`r`n  echo HUB123 device`r`n)`r`nexit /b 0"
Start-Page
$status = Wait-Page 8770
Check ($status.robot.usb -eq 'HUB123') 'finds the robot on USB'

$job = Send-Code 8770
if ($job.state -ne 'done') { Write-Host $job.log }
Check ($job.state -eq 'done') 'builds and sends the code'
Check (Test-Path robot\build\outputs\apk\debug\robot-debug.apk) 'the app was built'
Check ((Get-Content $calls -Raw) -match '-s HUB123 install -r') 'the app was installed'

$bad = 'robot\src\robot\Mistake.java'
Set-Content $bad "package robot;`nclass Mistake { int x = }"
try { $job = Send-Code 8770 } finally { Remove-Item $bad }
Check ($job.state -eq 'failed' -and "$($job.details)" -match '^robot/src/robot/Mistake\.java:2: error') "shows a mistake's file and line: $($job.details)"

# 3. Pressing Run again finds the page that's already running
Start-Page
$end = (Get-Date).AddMinutes(2)
do { Start-Sleep 2; $again = Get-Content $log -Raw } until ($again -match 'BUILD \w+' -or (Get-Date) -gt $end)
Check ($again -match 'Already running: http://localhost:8770' -and $again -match 'BUILD SUCCESSFUL') "a second run opens the same page: $again"
Get-NetTCPConnection -LocalPort 8770 -State Listen | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }

# 4. The home page starts the digital twin and the send-code page
function Get-Home { try { Invoke-RestMethod 'http://localhost:8800/api/status' } catch { $null } }
function Wait-Home($what, $test) {
    $end = (Get-Date).AddMinutes(8)
    while ((Get-Date) -lt $end) {
        $script:status = Get-Home
        if ($status -and (& $test)) { Write-Host "ok: $what"; return }
        Start-Sleep 1
    }
    Get-Content $homeLog
    throw "FAILED: $what`n$($status | ConvertTo-Json -Depth 5)"
}
function Get-Runs { ([regex]::Matches(($status.pages | Where-Object id -eq twin).log, 'Running your latest code')).Count }
$homeLog = "$env:TEMP\home-$(Get-Random).log"
Start-Process cmd -ArgumentList '/c', ".\gradlew.bat --console=plain :robot:home > `"$homeLog`" 2>&1" -WindowStyle Hidden | Out-Null
Wait-Home 'the home page has the send-code page and the twin' { @($status.pages | Where-Object url).Count -eq 2 }
Wait-Home "the twin runs the robot's code" { (Get-Runs) -ge 1 }
Add-Content 'robot\src\robot\Robot.java' '// saved'
Wait-Home 'saving a file runs the new code' { (Get-Runs) -ge 2 }
Invoke-RestMethod 'http://localhost:8800/api/press' -Method Post -Body 'tune' | Out-Null
Wait-Home 'the Tuning demo starts' { $status.play.url -and $status.play.state -eq 'running' }
Get-NetTCPConnection -LocalPort 8800 -State Listen | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
Start-Sleep 5
Check (-not (Get-NetTCPConnection -LocalPort 8780, 8770 -State Listen -ErrorAction SilentlyContinue)) 'the pages stop with the home page'
Get-NetTCPConnection -LocalPort 8765 -State Listen -ErrorAction SilentlyContinue | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
Write-Host 'All passed'
exit 0
