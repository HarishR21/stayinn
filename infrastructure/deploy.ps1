# US01-01 only supplies the read-only smoke checks. Rollout belongs to US01-02.
param(
    [Parameter(Mandatory)][switch]$SmokeOnly,
    [uri]$Origin = 'https://localhost:8443'
)
$ErrorActionPreference = 'Stop'
if (!$SmokeOnly -or $Origin.Scheme -ne 'https' -or !$Origin.IsLoopback) {
    throw 'Only local HTTPS smoke checks are enabled.'
}
foreach ($path in '/', '/about', '/swagger-ui.html', '/v3/api-docs') {
    $url = [uri]::new($Origin, $path)
    $response = (& curl.exe --noproxy '*' -fsSL --max-time 30 --proto '=https' $url.AbsoluteUri) -join "`n"
    $marker = switch ($path) {
        '/v3/api-docs' { 'StayInn API' }
        '/swagger-ui.html' { 'swagger-ui' }
        default { '<app-root' }
    }
    if ($LASTEXITCODE -ne 0 -or $response -notmatch $marker) {
        throw "Unexpected response from $url"
    }
    Write-Output "OK $url"
}
