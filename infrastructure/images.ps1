$services = 'backend','frontend'
$revision = if (Test-Path "$out\revision.txt") { Get-Content "$out\revision.txt" }
function Get-ImageId($ref) {
    $id = Invoke-Checked docker image inspect --format '{{.Id}}' $ref
    if ($id -notmatch '^sha256:[0-9a-f]{64}$') { throw 'Invalid image ID' }
    return $id
}
function Invoke-Scan($kind,$subject,$name,$scanners) {
    $options = @('--cache-dir',"$homeDir\trivy",'--timeout','30m','--scanners',$scanners,
        '--severity','HIGH,CRITICAL','--format','json','--quiet')
    if ($custom -and $env:IGNORE_UNFIXED -eq 'true') { $options += '--ignore-unfixed' }
    if ($kind -eq 'fs') {
        foreach ($path in '.git','backend/target','frontend/node_modules','frontend/dist','frontend/coverage','frontend/.angular') {
            $options += @('--skip-dirs',"$app/$path")
        }
    } else { $options += @('--image-src','docker') }
    $json = Invoke-Checked trivy $kind @options $subject
    $report = ($json -join "`n") | ConvertFrom-Json
    if (!$report.SchemaVersion) { throw "Missing Trivy output for $name" }
    $findings = @(foreach ($result in $report.Results) {
        foreach ($v in $result.Vulnerabilities) {
            [pscustomobject]@{target=$result.Target; id=$v.VulnerabilityID; severity=$v.Severity; package=$v.PkgName; fixed=$v.FixedVersion}
        }
        foreach ($secret in $result.Secrets) {
            [pscustomobject]@{target=$result.Target; id=$secret.RuleID; severity=$secret.Severity; line=$secret.StartLine}
        }
    })
    ConvertTo-Json -InputObject $findings | Set-Content "$out\trivy-$name.json"
    $critical = @($findings | Where-Object severity -eq CRITICAL).Count
    $high = @($findings | Where-Object severity -eq HIGH).Count
    Write-Output "$name HIGH=$high CRITICAL=$critical"
    if ($critical -gt (Get-Limit MAX_CRITICAL 0) -or $high -gt (Get-Limit MAX_HIGH 0)) {
        if (!$custom -or $env:FAIL_ON_SCAN_FINDINGS -eq 'true') { throw "Trivy findings exceed $name thresholds" }
        Write-Warning "CUSTOM accepts $name findings"
    }
}
if ($Action -eq 'scanSource') {
    $scanners = @()
    if ('dependencies' -in $actions) { $scanners += 'vuln' }
    if ('secrets' -in $actions) { $scanners += 'secret' }
    Invoke-Scan fs $app source ($scanners -join ',')
    return
}
if ($Action -eq 'images') {
    foreach ($service in $services) {
        $repo = "harishr21/stayinn-$service"
        if ('existing' -in $actions) {
            $ref = "$repo`:$env:EXISTING_IMAGE_TAG"
            Invoke-Checked docker pull $ref
            $id = Get-ImageId $ref
            $meta = (Invoke-Checked docker image inspect $id | ConvertFrom-Json) | Select-Object -First 1
            $sha = $meta.Config.Labels.'org.opencontainers.image.revision'
            if ($sha -notmatch '^[0-9a-f]{40}$' -or ($revision -and $sha -ne $revision)) { throw 'Unlabelled or mixed revision pair' }
            $revision = $sha
            $ref = $meta.RepoDigests | Where-Object { $_.StartsWith("$repo@") } | Select-Object -First 1
            if (!$ref) { throw 'Missing registry digest' }
        } elseif ("build$service" -in $actions) {
            $ref = "stayinn-ci-$service`:$($revision.Substring(0,12))-$env:BUILD_NUMBER"
            $options = @('--label',"org.opencontainers.image.revision=$revision",'-t',$ref)
            if ($env:USE_BUILD_CACHE -eq 'false') { $options += '--no-cache' }
            if ($env:PULL_BASE_IMAGES -eq 'true') { $options += '--pull' }
            Invoke-Checked docker build @options "$app\$service"
            $id = Get-ImageId $ref
        } else { continue }
        $pair[$service] = @{id=$id; ref=$ref; repo=$repo; sha=$revision}
    }
    $pair | ConvertTo-Json | Set-Content $pairFile
    return
}
if ($Action -eq 'scanImages') {
    foreach ($service in $services) {
        if ($pair[$service]) { Invoke-Scan image $pair[$service].id $service vuln }
    }
    return
}
# Bind credentials only around trusted publication. Never execute application files here.
$env:DOCKER_CONFIG = Join-Path $env:TEMP ("stayinn-" + [guid]::NewGuid())
$null = New-Item -ItemType Directory $env:DOCKER_CONFIG
try {
    $env:HUB_TOKEN | docker login --username $env:HUB_USER --password-stdin
    if ($LASTEXITCODE) { throw 'Docker Hub authentication failed' }
    Remove-Item Env:HUB_TOKEN
    foreach ($service in $services) {
        $image = $pair[$service]
        if ($image.repo -ne "harishr21/stayinn-$service" -or $image.sha -ne $revision -or
            (Get-ImageId $image.ref) -ne $image.id) { throw "Unexpected $service identity" }
    }
    $tags = if ($Action -eq 'stable') { 'stable' } else { $revision.Substring(0,12); "build-$env:BUILD_NUMBER" }
    foreach ($tag in $tags) {
        foreach ($service in $services) {
            $image = $pair[$service]
            $dest = "$($image.repo):$tag"
            Invoke-Checked docker tag $image.id $dest
            for ($attempt=1; $attempt -le 3; $attempt++) {
                $log = docker push $dest
                if (!$LASTEXITCODE) { break }
                if ($attempt -eq 3) { throw "Failed to publish $dest" }
                Start-Sleep -Seconds 5
            }
            if (($log -join ' ') -notmatch 'digest:\s+(sha256:[0-9a-f]{64})') { throw "Missing digest for $dest" }
            $image.ref = "$($image.repo)@$($Matches[1])"
            Invoke-Checked docker pull $image.ref
            if ((Get-ImageId $image.ref) -ne $image.id) { throw 'Registry identity mismatch' }
            "$dest $($image.ref)" | Add-Content "$out\published.txt"
        }
    }
    $pair | ConvertTo-Json | Set-Content $pairFile
} finally {
    docker logout | Out-Null
    Remove-Item -LiteralPath (Join-Path $env:DOCKER_CONFIG 'config.json') -Force -ErrorAction SilentlyContinue
}
