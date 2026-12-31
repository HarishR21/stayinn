param(
    [switch]$TestAdmin,
    [switch]$TrustCertificate
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$settings = Join-Path $root '.env'
$template = Join-Path $root '.env.example'

function New-StayInnSecret {
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return [BitConverter]::ToString($bytes).Replace('-', '')
}

# Import a legacy pointer once. Existing root values take precedence.
$lines = @()
if (Test-Path -LiteralPath $settings) {
    $lines = @(Get-Content -LiteralPath $settings -Encoding UTF8)
}
$sources = @()
foreach ($line in $lines) {
    if ($line -match '^STAYINN_ENV_FILE=(.+)$') {
        $legacy = $Matches[1].Trim().Trim('"').Trim("'")
        if (![IO.Path]::IsPathRooted($legacy)) { $legacy = Join-Path $root $legacy }
        $sources += Get-Content -LiteralPath $legacy -Encoding UTF8
    }
}
$lines = @($lines | Where-Object { $_ -notmatch '^(STAYINN_ENV_FILE|TLS_DIR)=' })
$sources += Get-Content -LiteralPath $template -Encoding UTF8
foreach ($line in $sources) {
    if ($line -match '^([A-Za-z_][A-Za-z0-9_]*)=' ) {
        $name = $Matches[1]
        if ($name -notin 'STAYINN_ENV_FILE','TLS_DIR' -and !($lines -match "^$name=")) {
            $lines += $line
        }
    }
}
$secrets = @('DB_PASSWORD','MINIO_ROOT_PASSWORD','OTP_SECRET','STAYINN_DEMO_PASSWORD')
if ($TestAdmin) {
    $secrets += 'TEST_ADMIN_PASSWORD'
    if (!($lines -match '^TEST_ADMIN_PASSWORD=')) { $lines += 'TEST_ADMIN_PASSWORD=' }
}
foreach ($name in $secrets) {
    if ($lines -match "^$name=\s*$") {
        $lines = $lines -replace "^$name=\s*$", "$name=$(New-StayInnSecret)Aa1!"
    }
}
[IO.File]::WriteAllLines($settings,[string[]]$lines)

# Both local stacks use the same required, untracked TLS pair.
$directory = Join-Path $root 'infrastructure/certs'
$null = New-Item -ItemType Directory -Force -Path $directory
$cert = Join-Path $directory 'localhost.crt'
$key = Join-Path $directory 'localhost.key'
if (!(Test-Path $cert) -and !(Test-Path $key)) {
    $openssl = "$env:ProgramFiles\Git\usr\bin\openssl.exe"
    if (!(Test-Path $openssl)) { throw 'Install Git for Windows with OpenSSL or supply both TLS files in infrastructure/certs.' }
    & $openssl req -x509 -newkey rsa:3072 -nodes -days 180 -keyout $key -out $cert -subj '/CN=localhost/O=StayInn Development' -addext 'subjectAltName=DNS:localhost,IP:127.0.0.1' -addext 'basicConstraints=critical,CA:FALSE' -addext 'extendedKeyUsage=serverAuth'
    if ($LASTEXITCODE) { throw 'Certificate generation failed.' }
}
if (!(Test-Path $key -PathType Leaf) -or !(Test-Path $cert -PathType Leaf)) {
    throw 'Incomplete TLS pair. Supply localhost.crt and localhost.key in infrastructure/certs.'
}
if ($TrustCertificate) {
    Import-Certificate -FilePath $cert -CertStoreLocation Cert:\CurrentUser\Root | Select-Object Subject,Thumbprint
}
Write-Output "Settings ready at $settings"
