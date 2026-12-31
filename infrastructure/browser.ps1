if ('frontend' -notin $actions -and 'contract' -notin $actions) { Install-Frontend }
Set-Location "$app\frontend"
Invoke-Checked .\node_modules\.bin\playwright.cmd install chromium
$env:HTTPS_PORT = '8448'
$env:MAILPIT_PORT = '8030'
$env:STAYINN_ORIGIN = "https://localhost:$env:HTTPS_PORT"
$env:STAYINN_RESTART_CHECK = '0'
$env:CI_TLS = "$homeDir\certs"
$env:CI_BACKEND = $pair.backend.ref
$env:CI_FRONTEND = $pair.frontend.ref
$env:DB_USER = 'stayinn'
$env:MINIO_ROOT_USER = 'stayinnci'
$env:MINIO_BUCKET = 'stayinn-ci'
foreach ($key in 'DB_PASSWORD','MINIO_ROOT_PASSWORD','TEST_ADMIN_PASSWORD','OTP_SECRET') {
    [Environment]::SetEnvironmentVariable($key,([guid]::NewGuid().ToString('N') + 'Aa1!'))
}
$env:PLAYWRIGHT_JUNIT_OUTPUT_FILE = "$out\browser\playwright.xml"
$null = New-Item -ItemType Directory "$out\browser"
$compose = @('compose','-p',"stayinn-ci-$env:BUILD_NUMBER",'-f',"$PSScriptRoot\compose.yml",
             '-f',"$PSScriptRoot\compose.test.yml",'--profile','development')
# Run regular suites only. Redirect legacy fixture URLs in disposable copies.
$null = New-Item -ItemType Directory ci-specs
foreach ($spec in 'administration','guest-experience','interface','partner','registration','room-wizard','scaffold','search','workspace') {
    $source = Get-Content "e2e/$spec.spec.ts" -Raw -Encoding UTF8
    $source = $source.Replace('localhost:8443','localhost:8448').Replace('localhost:8025','localhost:8030')
    [IO.File]::WriteAllText("$app\frontend\ci-specs\$spec.spec.ts",$source)
}
try {
    Invoke-Checked docker @compose up --no-build --wait --wait-timeout $env:HEALTH_TIMEOUT_SECONDS
    & "$PSScriptRoot\deploy.ps1" -SmokeOnly -Origin $env:STAYINN_ORIGIN
    & .\node_modules\.bin\playwright.cmd test ci-specs --workers=1 --reporter=junit
    Assert-TestReport browser $LASTEXITCODE
} finally {
    if (!$custom -or $env:CLEAN_TEST_ENVIRONMENT -eq 'true') {
        Invoke-Checked docker @compose down --volumes
    }
}
