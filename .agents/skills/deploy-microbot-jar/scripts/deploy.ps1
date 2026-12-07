[CmdletBinding()]
param(
    [switch]$SkipBuild = $false,
    [switch]$ForceKill = $false
)

$ErrorActionPreference = "Stop"

Write-Host "=== Microbot Shaded Jar Deployment ===" -ForegroundColor Cyan

# 1. Determine Project Root and Jagex/RuneLite Target Dir
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$projectRoot = Resolve-Path (Join-Path $scriptDir "..\..\..")
if (!(Test-Path (Join-Path $projectRoot "build.gradle.kts"))) {
    if (Test-Path "c:\DEV\Microbot\build.gradle.kts") {
        $projectRoot = "c:\DEV\Microbot"
    } else {
        $projectRoot = Get-Location
    }
}
Write-Host "Project Root: $projectRoot"

$rldir = "$env:LOCALAPPDATA\RuneLite"
if (!(Test-Path $rldir)) {
    throw "RuneLite installation folder not found at: $rldir"
}

# 2. Build Shaded Jar (unless skipped)
if (-not $SkipBuild) {
    Write-Host "`n[1/4] Building latest shaded jar via Gradle..." -ForegroundColor Yellow
    $java21Path = "C:\Program Files\Java\jdk-21"
    if (Test-Path $java21Path) {
        $env:JAVA_HOME = $java21Path
        $env:PATH = "$java21Path\bin;$env:PATH"
    }

    Push-Location $projectRoot
    try {
        & .\gradlew.bat :client:assemble :hwid-agent:jar
        if ($LASTEXITCODE -ne 0) {
            throw "Gradle build failed with exit code $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }
} else {
    Write-Host "`n[1/4] Skipping build (using existing jar)..." -ForegroundColor Yellow
}

# 3. Locate Shaded Jar and HWID Agent Jar
$buildLibs = Join-Path $projectRoot "runelite-client\build\libs"
$jarFile = Get-ChildItem -Path $buildLibs -Filter "client-*-shaded.jar" -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (!$jarFile) {
    $jarFile = Get-ChildItem -Path $buildLibs -Filter "microbot-*.jar" -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending | Select-Object -First 1
}

if (!$jarFile -or !(Test-Path $jarFile.FullName)) {
    throw "No shaded jar found in $buildLibs. Please run build without -SkipBuild."
}
Write-Host "Source Jar: $($jarFile.FullName) ($([math]::Round($jarFile.Length / 1MB, 2)) MB)"

$agentBuildLibs = Join-Path $projectRoot "hwid-agent\build\libs"
$agentJarFile = Get-ChildItem -Path $agentBuildLibs -Filter "hwid-agent-*.jar" -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -notlike "*-sources.jar" -and $_.Name -notlike "*-javadoc.jar" } |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1
if (!$agentJarFile -or !(Test-Path $agentJarFile.FullName)) {
    throw "No hwid-agent jar found in $agentBuildLibs. Please run build without -SkipBuild."
}
Write-Host "Agent Jar: $($agentJarFile.FullName) ($([math]::Round($agentJarFile.Length / 1KB, 2)) KB)"

# 4. Check Running Client Instances
$activeProcesses = Get-Process -Name "RuneLite" -ErrorAction SilentlyContinue
if ($activeProcesses) {
    if ($ForceKill) {
        Write-Host "Closing running RuneLite process..." -ForegroundColor Yellow
        $activeProcesses | Stop-Process -Force
        Start-Sleep -Seconds 1
    } else {
        Write-Host "Note: RuneLite is currently open. If the jar copy encounters a file lock, close the client first or use -ForceKill." -ForegroundColor Yellow
    }
}

# 5. Backup originals if not already backed up
Write-Host "`n[2/4] Ensuring backups exist..." -ForegroundColor Yellow
$officialJarBak = Join-Path $rldir "RuneLite.jar.official.bak"
$officialConfigBak = Join-Path $rldir "config.json.official.bak"
$targetJar = Join-Path $rldir "RuneLite.jar"
$targetAgent = Join-Path $rldir "hwid-agent.jar"
$targetConfig = Join-Path $rldir "config.json"

if ((Test-Path $targetJar) -and !(Test-Path $officialJarBak)) {
    Copy-Item $targetJar $officialJarBak -Force
    Write-Host "Created official jar backup: $officialJarBak" -ForegroundColor Green
}

if ((Test-Path $targetConfig) -and !(Test-Path $officialConfigBak)) {
    Copy-Item $targetConfig $officialConfigBak -Force
    Write-Host "Created official config backup: $officialConfigBak" -ForegroundColor Green
}

# 6. Copy Shaded Jar and HWID Agent Jar to Target
Write-Host "`n[3/4] Copying shaded jar to $targetJar..." -ForegroundColor Yellow
Copy-Item $jarFile.FullName $targetJar -Force
Write-Host "Copying hwid-agent jar to $targetAgent..." -ForegroundColor Yellow
Copy-Item $agentJarFile.FullName $targetAgent -Force

# 7. Configure config.json
Write-Host "`n[4/4] Verifying config.json launcher wiring..." -ForegroundColor Yellow
if (Test-Path $targetConfig) {
    $config = Get-Content $targetConfig -Raw | ConvertFrom-Json
    $config | Add-Member -MemberType NoteProperty -Name mainClass -Value "net.runelite.client.RuneLite" -Force
    $classPathList = if ($config.PSObject.Properties['classPath'] -and $null -ne $config.classPath) {
        @($config.classPath)
    } else {
        @("RuneLite.jar")
    }
    $config | Add-Member -MemberType NoteProperty -Name classPath -Value @($classPathList) -Force

    $existingVmArgs = if ($config.PSObject.Properties['vmArgs'] -and $null -ne $config.vmArgs) {
        @($config.vmArgs)
    } else {
        @()
    }
    $cleanVmArgs = @(
        $existingVmArgs | Where-Object {
            $_ -notmatch '^-javaagent:.*hwid-agent.*\.jar$' -and
            $_ -notmatch '^-Dmicrobot\.hwid\.spoof=' -and
            $_ -notmatch '^-Dmicrobot\.hwid\.launcherDisabled='
        }
    )
    $agentArgPath = $targetAgent -replace '\\', '/'
    $cleanVmArgs += "-javaagent:$agentArgPath"
    $cleanVmArgs += "-Dmicrobot.hwid.spoof=true"
    $config | Add-Member -MemberType NoteProperty -Name vmArgs -Value @($cleanVmArgs) -Force

    $json = $config | ConvertTo-Json -Depth 10
    [System.IO.File]::WriteAllText($targetConfig, ($json -replace "`r`n", "`n") + "`n", (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Configured config.json mainClass and hwid-agent vmArgs (UTF-8 without BOM)" -ForegroundColor Green
}

$finalJar = Get-Item $targetJar
$finalAgent = Get-Item $targetAgent
Write-Host "`n Deployment Complete!" -ForegroundColor Green
Write-Host "Target: $($finalJar.FullName)"
Write-Host "Size: $([math]::Round($finalJar.Length / 1MB, 2)) MB"
Write-Host "Updated: $($finalJar.LastWriteTime)"
Write-Host "Agent: $($finalAgent.FullName)"
Write-Host "Agent Size: $([math]::Round($finalAgent.Length / 1KB, 2)) KB"
Write-Host "Agent Updated: $($finalAgent.LastWriteTime)"
Write-Host "`nYou can now open Jagex Launcher and click 'Play'!" -ForegroundColor Cyan
