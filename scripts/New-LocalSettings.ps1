param(
    [string]$Directory = 'C:\All\Config\stayinn',
    [switch]$TestAdmin,
    [switch]$TrustCertificate
)
$ErrorActionPreference = 'Stop'
$Directory = [IO.Path]::GetFullPath($Directory)
$openssl = "$env:ProgramFiles\Git\usr\bin\openssl.exe"
if (!(Test-Path $openssl)) { throw 'Install Git for Windows with OpenSSL first.' }
$null = New-Item -ItemType Directory -Force -Path $Directory
$cert = Join-Path $Directory 'localhost.crt'
$key = Join-Path $Directory 'localhost.key'
$settings = Join-Path $Directory 'local.env'

if (!(Test-Path $cert) -and !(Test-Path $key)) {
    & $openssl req -x509 -newkey rsa:3072 -nodes -days 180 -keyout $key -out $cert -subj '/CN=localhost/O=StayInn Development' -addext 'subjectAltName=DNS:localhost,IP:127.0.0.1' -addext 'basicConstraints=critical,CA:FALSE' -addext 'extendedKeyUsage=serverAuth'
    if ($LASTEXITCODE) { throw 'Certificate generation failed.' }
}
if (!(Test-Path $key) -or !(Test-Path $cert)) { throw 'Incomplete TLS pair. Check the local settings directory.' }
if (!(Test-Path $settings)) {
    $template = Get-Content "$PSScriptRoot/../infrastructure/.env.example" -Raw
    $db = & $openssl rand -hex 24
    $storage = & $openssl rand -hex 24
    if (!$db -or !$storage) { throw 'Credential generation failed.' }
    $values = $template.Replace('change-db-password',$db).Replace('change-store-password',$storage).Replace('C:/All/Config/stayinn',$Directory.Replace('\','/'))
    [IO.File]::WriteAllText($settings, $values)
}
if (!(Select-String -LiteralPath $settings -Pattern '^OTP_SECRET=' -Quiet)) {
    $otp = & $openssl rand -hex 32
    if (!$otp) { throw 'OTP key generation failed.' }
    [IO.File]::AppendAllText($settings, "`nOTP_SECRET=$otp`n")
}
if ($TestAdmin -and !(Select-String -LiteralPath $settings -Pattern '^TEST_ADMIN_PASSWORD=' -Quiet)) {
    $secret = & $openssl rand -hex 24
    if (!$secret) { throw 'Test Admin password generation failed.' }
    [IO.File]::AppendAllText($settings, "`nTEST_ADMIN_PASSWORD=${secret}Aa1!`n")
}
if ($TrustCertificate) {
    Import-Certificate -FilePath $cert -CertStoreLocation Cert:\CurrentUser\Root | Select-Object Subject,Thumbprint
}
Write-Output "Settings ready at $settings"
