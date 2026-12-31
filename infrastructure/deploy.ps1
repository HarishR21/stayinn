# Read-only checks shared by the original local stack and Jenkins target.ps1.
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
function Read-StayInnJson($path) {
    $url = [uri]::new($Origin,$path)
    $json = (& curl.exe --noproxy '*' -fsS --max-time 30 --proto '=https' $url.AbsoluteUri) -join ''
    if ($LASTEXITCODE) { throw "API smoke request failed at $url" }
    return $json | ConvertFrom-Json
}
$cities = Read-StayInnJson '/api/v1/cities'
if ($null -eq $cities.items) { throw 'Unexpected city response' }
if ($cities.items.Count) {
    $tomorrow = [DateTime]::UtcNow.AddMinutes(330).Date.AddDays(1)
    $arrival = $tomorrow.ToString('yyyy-MM-dd')
    $departure = $tomorrow.AddDays(1).ToString('yyyy-MM-dd')
    $search = Read-StayInnJson "/api/v1/hotels?cityId=$($cities.items[0].id)&checkIn=$arrival&checkOut=$departure&room=2,0"
    if ($null -eq $search.items) { throw 'Unexpected hotel search response' }
    Write-Output 'OK proxied hotel search'
} else { Write-Output 'Empty catalog. City lookup passed, hotel search skipped.' }
