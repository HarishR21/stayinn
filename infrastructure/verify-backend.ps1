$ErrorActionPreference = 'Stop'
Push-Location "$PSScriptRoot/../backend"
try {
    & .\mvnw.cmd -B -ntp clean verify
    if ($LASTEXITCODE) { throw 'Backend verification failed.' }
} finally {
    Pop-Location
}
