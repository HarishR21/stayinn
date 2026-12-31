param([Parameter(Mandatory)][string]$Action)
$ErrorActionPreference = 'Stop'
$root = (Get-Location).Path
$app = "$root\app"
$out = "$root\evidence"
$null = New-Item -ItemType Directory -Force -Path $out
$actions = $env:ACTIONS.Split(',')
$custom = $env:RUN_MODE -eq 'CUSTOM'
$homeDir = $env:STAYINN_HOME
if (!$homeDir) { $homeDir = "$env:ProgramData\StayInn\jenkins" }
function Invoke-Checked($command) {
    & $command @args
    if ($LASTEXITCODE) { throw "$command failed ($LASTEXITCODE)" }
}
function Get-Limit($name, $default) {
    if ($custom) { return [int][Environment]::GetEnvironmentVariable($name) }
    return $default
}
function Assert-TestReport($suite, $exitCode) {
    $reports = @(Get-ChildItem "$out\$suite" -Filter '*.xml')
    if (!$reports) { throw "Missing $suite report" }
    $failures = 0
    foreach ($file in $reports) {
        [xml]$xml = Get-Content $file.FullName -Raw -Encoding UTF8
        $failures += $xml.SelectNodes('//testcase/failure|//testcase/error').Count
        foreach ($node in @($xml.SelectNodes('//properties|//system-out|//system-err'))) {
            $null = $node.ParentNode.RemoveChild($node)
        }
        $xml.Save($file.FullName)
    }
    if ($exitCode -and !$failures) { throw "$suite runner failed ($exitCode)" }
    if ($failures -and $custom -and $env:FAIL_FAST -eq 'true') { throw "$suite failed (fail fast)" }
}
function Install-Frontend {
    Set-Location "$app\frontend"
    Invoke-Checked npm.cmd ci --no-audit --no-fund
}
function Invoke-SourceAction {
    switch ($Action) {
        checkout {
            if ('backend' -in $actions -or 'contract' -in $actions) {
                $java = Invoke-Checked java --version
                if ($java[0] -notmatch '\b25[. ]') { throw 'Select JDK 25' }
            }
            if ('frontend' -in $actions -or 'contract' -in $actions -or 'browser' -in $actions) {
                if ((Invoke-Checked node --version) -notmatch '^v24\.') { throw 'Select Node 24' }
            }
            if ('integration' -in $actions -or 'images' -in $actions -or 'contract' -in $actions) {
                if ((Invoke-Checked docker info --format '{{.OSType}}') -ne 'linux') { throw 'Docker Linux engine required' }
            }
            $branch = $env:BRANCH
            if (!$branch -or $branch.StartsWith('-')) { throw 'Invalid branch' }
            Invoke-Checked git check-ref-format "refs/heads/$branch"
            Invoke-Checked git init -q app
            Set-Location $app
            Invoke-Checked git remote add origin https://github.com/HarishR21/stayinn.git
            Invoke-Checked git fetch --no-tags origin "refs/heads/$branch"
            $sha = (Invoke-Checked git rev-parse FETCH_HEAD)
            if ($env:REVISION) {
                if ($env:REVISION -notmatch '^[a-f0-9]{40}$') { throw 'Supply a full commit SHA' }
                $sha = $env:REVISION.ToLowerInvariant()
                Invoke-Checked git merge-base --is-ancestor $sha FETCH_HEAD
            }
            Invoke-Checked git checkout --detach $sha
            if ((Invoke-Checked git rev-parse HEAD) -ne $sha) { throw 'Revision changed' }
            $sha | Set-Content "$out\revision.txt" -Encoding ascii
            Write-Output "$branch pinned at $sha for $env:TARGET_ENV"
        }
        backend {
            $null = New-Item -ItemType Directory "$out\backend"
            Set-Location "$app\backend"
            $integration = @(Get-ChildItem src/test -Recurse -Filter '*Tests.java' |
                Where-Object { Select-String -LiteralPath $_.FullName -Pattern '@SpringBootTest|@Testcontainers' -Quiet } |
                ForEach-Object { $_.BaseName })
            if (!$integration) { throw 'No integration suite detected' }
            $options = @('-Dmaven.test.failure.ignore=true','-DfailIfNoTests=true')
            if ('unit' -notin $actions) { $options += '-Dtest=' + ($integration -join ',') }
            if ('integration' -notin $actions) { $options += '-Dtest=' + (($integration | ForEach-Object { "!$_" }) -join ',') }
            & .\mvnw.cmd -B -ntp clean verify @options
            $code = $LASTEXITCODE
            Copy-Item target/surefire-reports/TEST-*.xml "$out\backend"
            Assert-TestReport backend $code
            if ($code) { throw 'Maven verification did not complete' }
            if ('coverage' -in $actions) {
                & "$PSScriptRoot\..\scripts\Measure-BackendCoverage.ps1" -ReportPath "$app\backend\target\site\jacoco\jacoco.csv" `
                    -Overall (Get-Limit MIN_BACKEND_OVERALL 80) -Business (Get-Limit MIN_BACKEND_BUSINESS 90) `
                    -ReportOnly:($custom -and $env:FAIL_ON_LOW_COVERAGE -eq 'false') | Tee-Object "$out\backend-coverage.txt"
            }
        }
        frontend {
            Install-Frontend
            Invoke-Checked npm.cmd run build
            $null = New-Item -ItemType Directory "$out\frontend"
            $options = @('--watch=false','--reporters=junit',"--output-file=$out\frontend\vitest.xml")
            if ('coverage' -in $actions) {
                $options += '--coverage'
                # Only the disposable checkout changes. Apply the chosen line gate below.
                $angular = Get-Content angular.json -Raw -Encoding UTF8
                $original = $angular
                $angular = $angular -replace '("coverageThresholds"\s*:\s*\{\s*"lines"\s*:\s*)\d+', '${1}0'
                [IO.File]::WriteAllText("$app\frontend\angular.json",$angular)
            }
            try {
                & npm.cmd test -- @options
                $code = $LASTEXITCODE
            } finally {
                if ('coverage' -in $actions) { [IO.File]::WriteAllText("$app\frontend\angular.json",$original) }
            }
            Assert-TestReport frontend $code
            $global:LASTEXITCODE = 0
            if ('coverage' -in $actions) {
                $summary = Get-ChildItem coverage -Recurse -Filter coverage-summary.json | Select-Object -First 1
                $lines = (Get-Content $summary.FullName -Raw | ConvertFrom-Json).total.lines
                if (!$lines.total) { throw 'Frontend coverage unmeasured' }
                $lines | ConvertTo-Json | Set-Content "$out\frontend-coverage.json"
                if (100*$lines.covered/$lines.total -lt (Get-Limit MIN_FRONTEND_BUSINESS 75)) {
                    if (!$custom -or $env:FAIL_ON_LOW_COVERAGE -eq 'true') { throw 'Low frontend coverage' }
                    Write-Warning 'Low frontend coverage'
                }
            }
        }
        contract {
            if (!(Test-Path "$app\backend\target\openapi.json")) {
                Set-Location "$app\backend"
                Invoke-Checked .\mvnw.cmd -B -ntp '-Dtest=BackendApplicationTests#exportContract' test
            }
            if ('frontend' -notin $actions) { Install-Frontend }
            Set-Location "$app\frontend"
            Invoke-Checked npm.cmd run api:check
        }
    }
}
if ($Action -in 'checkout','backend','frontend','contract') { Invoke-SourceAction; return }
$pairFile = "$out\images.json"
$pair = @{}
if (Test-Path $pairFile) {
    $data = Get-Content $pairFile -Raw | ConvertFrom-Json
    foreach ($item in $data.psobject.Properties) { $pair[$item.Name] = $item.Value }
}
switch ($Action) {
    { $_ -in 'scanSource','images','scanImages','push','stable' } { . "$PSScriptRoot\images.ps1" }
    browser { . "$PSScriptRoot\browser.ps1" }
    target { . "$PSScriptRoot\target.ps1" }
    default { throw "Unknown action $Action" }
}
