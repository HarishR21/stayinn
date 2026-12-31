# Run after backend/mvnw.cmd verify. Extend this selection when adding business modules.
param(
    [string]$ReportPath = "$PSScriptRoot/../backend/target/site/jacoco/jacoco.csv",
    [int]$Overall = 80, [int]$Business = 90, [switch]$ReportOnly
)
$ErrorActionPreference = 'Stop'
$report = Import-Csv -LiteralPath $ReportPath
$logic = $report | Where-Object {
    ($_.PACKAGE -eq 'com.stayinn.auth' -and
        $_.CLASS -match '^(AccountService|InvitationService|LinkToken|AuthHistory|AuthLimits|LoginService|RegistrationInput|RegistrationService|PasswordService|ProfileService|ResetService|ResetMail|SessionService|OtpCodes)(\.|$)') -or
    ($_.PACKAGE -eq 'com.stayinn.partner' -and $_.CLASS -match '^PartnerService(\.|$)') -or
    ($_.PACKAGE -in 'com.stayinn.notification','com.stayinn.jobs') -or
    ($_.PACKAGE -in 'com.stayinn.hotel','com.stayinn.inventory','com.stayinn.pricing','com.stayinn.search','com.stayinn.coupon' -and $_.CLASS -notmatch 'Controller(\.|$)') -or
    ($_.PACKAGE -in 'com.stayinn.booking','com.stayinn.frontdesk','com.stayinn.review','com.stayinn.commission','com.stayinn.reporting' -and $_.CLASS -notmatch 'Controller(\.|$)') -or
    ($_.PACKAGE -eq 'com.stayinn.config' -and $_.CLASS -eq 'SessionExpiry')
}

function Measure-StayInnLines($Name, $Rows, $Minimum) {
    $covered = ($Rows | Measure-Object LINE_COVERED -Sum).Sum
    $total = $covered + ($Rows | Measure-Object LINE_MISSED -Sum).Sum
    if (!$total) { throw "$Name is unmeasured." }
    $percent = 100 * $covered / $total
    Write-Output ("{0} {1}/{2} ({3:F2}%)" -f $Name, $covered, $total, $percent)
    if ($percent -lt $Minimum) {
        if (!$ReportOnly) { throw "$Name is below $Minimum%." }
        Write-Warning "$Name is below $Minimum%."
    }
}

Measure-StayInnLines 'Backend overall' $report $Overall
Measure-StayInnLines 'Backend business logic' $logic $Business
