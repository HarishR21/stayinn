# Both targets are loopback-only. Each gets its own role, database and object volume.
if ($env:TARGET_ENV -notin 'HOSTED','ISOLATED') { throw 'Unknown target' }
$name = $env:TARGET_ENV.ToLowerInvariant()
$project = "stayinn-$name"
$dir = "$homeDir\$name"
$settings = "$dir\.env"
$historyFile = "$dir\history.json"
$dbContainer = $env:STAYINN_PG_CONTAINER
if (!$dbContainer) { $dbContainer = 'stayinn-demo-db-1' }
$env:HTTPS_PORT = if ($name -eq 'hosted') { '8447' } else { '8446' }
$env:MAILPIT_PORT = if ($name -eq 'hosted') { '8029' } else { '8028' }
$origin = "https://localhost:$env:HTTPS_PORT"
$env:CI_TLS = "$homeDir\certs"
$env:PG_NETWORK = "$project-postgres"
$env:ASSETS = "$dir\assets"
$null = New-Item -ItemType Directory -Force $dir
if (!(Test-Path "$env:CI_TLS\localhost.crt") -or !(Test-Path "$env:CI_TLS\localhost.key")) {
    throw "Supply the localhost TLS pair in $env:CI_TLS"
}
if (!(Test-Path $settings)) {
    $lines = foreach ($line in Get-Content "$PSScriptRoot\..\.env.example") {
        if ($line -match '^(DB_PASSWORD|MINIO_ROOT_PASSWORD|OTP_SECRET|STAYINN_DEMO_PASSWORD)=') {
            "$($Matches[1])=$([guid]::NewGuid().ToString('N'))Aa1!"
        } elseif ($line -match '^(MINIO_|RAZORPAY_)') { $line }
    }
    $lines | Set-Content $settings -Encoding ascii
}
$password = ((Get-Content $settings | Where-Object { $_ -match '^DB_PASSWORD=' }) -replace '^DB_PASSWORD=','')
if ($password -notmatch '^[a-zA-Z0-9!_-]{20,128}$') { throw 'Invalid Jenkins database password format' }
$env:DB_PASSWORD = $password
$env:DB_USER = "stayinn_$name"
$pgUser = Invoke-Checked docker exec $dbContainer printenv POSTGRES_USER
$compose = @('compose','-p',$project,'--env-file',$settings,'-f',"$PSScriptRoot\compose.yml",
             '-f',"$PSScriptRoot\compose.test.yml",'-f',"$PSScriptRoot\compose.hosted.yml",'--profile','development')
function Invoke-Db($sql,$database='postgres') {
    $value = $sql | docker exec -i $dbContainer psql -X -qAt -v ON_ERROR_STOP=1 -U $pgUser -d $database
    if ($LASTEXITCODE) { throw "Database operation failed on $database" }
    return $value
}
function Get-Schema($db) {
    if ($db -notmatch "^stayinn_${name}_[0-9a-f]{12}$") { throw 'Unexpected database name' }
    return Invoke-Db "select md5(string_agg(script||':'||coalesce(checksum::text,'')||':'||success::text,',' order by installed_rank)) from flyway_schema_history" $db
}
function Backup-Database($db) {
    $file = "$db-$([guid]::NewGuid().ToString('N')).dump"
    Invoke-Checked docker exec $dbContainer pg_dump -U $pgUser -Fc -f "/tmp/$file" $db
    Invoke-Checked docker exec $dbContainer pg_restore --list "/tmp/$file" | Out-Null
    Invoke-Checked docker cp "$dbContainer`:/tmp/$file" "$dir\$file"
    Invoke-Checked docker exec $dbContainer unlink "/tmp/$file"
    Write-Output "Retained backup $file"
}
function Assert-Seed($db) {
    $query = @"
select (select count(*) from city)>=3 and (select count(*) from sellable_hotel)>=10
 and (select count(*) from coupon)>=3 and (select count(*) from account where role='ADMIN')>=1
 and (select count(*) from account where role='PARTNER')>=2 and (select count(*) from account where role='GUEST')>=5
 and (select count(*) from booking)>=120 and (select count(*) from property_image)>=60;
"@
    if ((Invoke-Db $query $db) -ne 't') { throw 'Demo data verification failed' }
}
function Set-Target($state,$seed) {
    $env:TARGET_DB = $state.db
    $env:SEED_ENABLED = $seed.ToString().ToLowerInvariant()
    foreach ($service in 'backend','frontend') {
        $image = $state.images.$service
        if ($image.sha -ne $state.sha -or $state.sha -notmatch '^[0-9a-f]{40}$') { throw 'Mixed deployment revisions' }
        if ($image.ref -match '^harishr21/stayinn-(backend|frontend)@sha256:[0-9a-f]{64}$') {
            Invoke-Checked docker pull $image.ref
        }
        $id = Invoke-Checked docker image inspect --format '{{.Id}}' $image.ref
        if ($id -ne $image.id) { throw "Changed $service image" }
        [Environment]::SetEnvironmentVariable("CI_$service".ToUpperInvariant(),$image.ref)
    }
    Invoke-Checked docker @compose up --no-build --pull never --wait --wait-timeout $env:HEALTH_TIMEOUT_SECONDS
    foreach ($service in 'backend','frontend') {
        $container = Invoke-Checked docker @compose ps -q $service
        if ((Invoke-Checked docker inspect --format '{{.Image}}' $container) -ne $state.images.$service.id) {
            throw "Unexpected $service container"
        }
    }
}

$history = @()
if (Test-Path $historyFile) { $history = @(Get-Content $historyFile -Raw | ConvertFrom-Json | ForEach-Object { $_ }) }
$previous = $history | Select-Object -First 1
$env:ENABLE_FLYWAY = 'true'
if ($custom -and $env:RUN_MIGRATIONS -eq 'false') {
    if (!$previous) { throw 'First deployment requires migrations' }
    $env:ENABLE_FLYWAY = 'false'
}
foreach ($service in 'backend','frontend') {
    $running = @(Invoke-Checked docker ps -a --filter "label=com.docker.compose.project=$project" --filter "label=com.docker.compose.service=$service" --format '{{.ID}}')
    if (!$previous -and !$running.Count) { continue }
    if (!$previous -or $running.Count -ne 1 -or (Invoke-Checked docker inspect --format '{{.Image}}' $running[0]) -ne $previous.images.$service.id) {
        throw 'Untracked or partial pair. Inspect target before proceeding.'
    }
}
if ($previous -and (Get-Schema $previous.db) -ne $previous.schema) { throw 'Untracked migration changes' }
$seed = $env:SEED_MODE -in 'IF_EMPTY','RESET_AND_SEED'
if ('rollback' -in $actions) {
    $selected = $history | Select-Object -Skip 1 | Where-Object {
        !$env:EXISTING_IMAGE_TAG -or $env:EXISTING_IMAGE_TAG -in $_.tag,$_.sha,$_.build
    } | Select-Object -First 1
    if (!$selected -or (Get-Schema $selected.db) -ne $selected.schema) { throw 'No compatible deployment in target history' }
    $state = $selected
} elseif ('deploy' -in $actions) {
    $state = [pscustomobject]@{images=$pair; sha=$pair.backend.sha; tag=$pair.backend.sha.Substring(0,12);
        build="build-$env:BUILD_NUMBER"; db=$previous.db; schema=$null}
} elseif (!$previous) {
    throw 'No recorded deployment for this operation'
} elseif (!$seed) {
    if ($env:SEED_MODE -eq 'VERIFY_ONLY') { Assert-Seed $previous.db }
    if ('smoke' -in $actions) { & "$PSScriptRoot\deploy.ps1" -SmokeOnly -Origin $origin }
    return
} else { $state = $previous.psobject.Copy() }
if ($previous -and 'backup' -in $actions) { Backup-Database $previous.db }
if (!$state.db -or $env:SEED_MODE -eq 'RESET_AND_SEED') {
    $state.db = "$($env:DB_USER)_$([guid]::NewGuid().ToString('N').Substring(0,12))"
    if (!(Invoke-Db "select 1 from pg_roles where rolname='$env:DB_USER'")) {
        Invoke-Db "create role $env:DB_USER login password '$password'"
    }
    Invoke-Db "create database $($state.db) owner $env:DB_USER"
}
if (!(Invoke-Checked docker network ls --filter "name=^$env:PG_NETWORK$" --format '{{.Name}}')) {
    Invoke-Checked docker network create $env:PG_NETWORK
}
$attached = Invoke-Checked docker network inspect --format '{{json .Containers}}' $env:PG_NETWORK | ConvertFrom-Json
$containerId = Invoke-Checked docker inspect --format '{{.Id}}' $dbContainer
if (!$attached.$containerId) { Invoke-Checked docker network connect --alias stayinn-pg $env:PG_NETWORK $dbContainer }
if (!(Test-Path $env:ASSETS)) {
    $null = New-Item -ItemType Directory $env:ASSETS
    Copy-Item "$PSScriptRoot\..\scripts\seeder" "$env:ASSETS\seeder" -Recurse
    Copy-Item "$PSScriptRoot\..\frontend\public\test\room-valid.png" $env:ASSETS
}
switch ($env:SEED_PROFILE) {
    MINIMAL { $env:DEMO_GUESTS='10'; $env:DEMO_BOOKINGS='120' }
    CUSTOM { $env:DEMO_GUESTS=$env:SEED_GUEST_COUNT; $env:DEMO_BOOKINGS=$env:SEED_BOOKING_COUNT }
    default { $env:DEMO_GUESTS='150'; $env:DEMO_BOOKINGS='2400' }
}
try {
    Set-Target $state $seed
    if (($seed -and $env:VERIFY_SEED_DATA -eq 'true') -or $env:SEED_MODE -eq 'VERIFY_ONLY') { Assert-Seed $state.db }
    if ('smoke' -in $actions) { & "$PSScriptRoot\deploy.ps1" -SmokeOnly -Origin $origin }
    $state.schema = Get-Schema $state.db
    if (!$state.schema) { throw 'Missing migration history' }
    $state | ConvertTo-Json -Depth 6 | Set-Content "$out\deployment.json"
    ConvertTo-Json -InputObject (@($state) + $history) -Depth 6 | Set-Content "$historyFile.new"
    Move-Item -LiteralPath "$historyFile.new" -Destination $historyFile -Force
} catch {
    $failure = $_
    if ('recover' -in $actions -and $previous) {
        $env:ENABLE_FLYWAY = 'true'
        if ((Get-Schema $previous.db) -ne $previous.schema) { throw "Recovery blocked by migration changes. $failure" }
        Set-Target $previous $false
        & "$PSScriptRoot\deploy.ps1" -SmokeOnly -Origin $origin
        Write-Output 'Previous image pair restored'
    } else { Write-Warning 'No previous pair or automatic rollback disabled. Inspect target before retrying.' }
    throw $failure
}
