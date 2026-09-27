[CmdletBinding()]
param(
    [string]$FrontendBaseUrl = "http://localhost:5173",
    [string]$BackendBaseUrl = "http://localhost:8080",
    [string]$CandidateEmail = "candidate@recruitai.local",
    [string]$CandidatePassword = "RecruitAI-demo-2026!",
    [int]$AnalysisWaitSeconds = 45
)

$ErrorActionPreference = "Stop"
$frontend = $FrontendBaseUrl.TrimEnd("/")
$backend = $BackendBaseUrl.TrimEnd("/")
$api = "$frontend/api/v1"
$origin = $frontend
$temporaryDirectory = Join-Path ([System.IO.Path]::GetTempPath()) ("recruitai-delivery-" + [guid]::NewGuid())
$downloadPath = Join-Path $temporaryDirectory "seed-cv.pdf"
$uploadedCvId = $null

function Assert-True([bool]$Condition, [string]$Message) {
    if (-not $Condition) { throw $Message }
}

function Invoke-JsonRequest {
    param(
        [Parameter(Mandatory)][string]$Uri,
        [string]$Method = "GET",
        [hashtable]$Headers = @{},
        [Microsoft.PowerShell.Commands.WebRequestSession]$WebSession,
        [object]$Body
    )
    $arguments = @{ Uri = $Uri; Method = $Method; Headers = $Headers; UseBasicParsing = $true }
    if ($null -ne $WebSession) { $arguments.WebSession = $WebSession }
    if ($null -ne $Body) {
        $arguments.ContentType = "application/json"
        $arguments.Body = $Body | ConvertTo-Json -Depth 10 -Compress
    }
    return Invoke-WebRequest @arguments
}

try {
    New-Item -ItemType Directory -Path $temporaryDirectory | Out-Null

    $deepRoute = Invoke-WebRequest -Uri "$frontend/candidate/jobs/00000000-0000-0000-0000-000000000001" -UseBasicParsing
    Assert-True ($deepRoute.StatusCode -eq 200 -and $deepRoute.Content -match '<div id="root">') "Frontend SPA fallback failed."
    $proxyConfig = Invoke-JsonRequest -Uri "$api/auth/config"
    Assert-True ($proxyConfig.StatusCode -eq 200) "Frontend /api proxy failed."

    $cors = Invoke-JsonRequest -Uri "$backend/api/v1/auth/config" -Headers @{ Origin = $origin }
    Assert-True ($cors.Headers["Access-Control-Allow-Origin"] -contains $origin) "Configured CORS origin was not echoed."
    Assert-True ($cors.Headers["Access-Control-Allow-Credentials"] -contains "true") "Credentialed CORS was not enabled."

    $blockedOrigin = $false
    try {
        Invoke-JsonRequest -Uri "$backend/api/v1/auth/config" -Headers @{ Origin = "https://untrusted.invalid" } | Out-Null
    } catch {
        $blockedOrigin = $_.Exception.Response.StatusCode.value__ -eq 403
    }
    Assert-True $blockedOrigin "An unconfigured CORS origin was not rejected."

    $session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
    $csrfResponse = Invoke-JsonRequest -Uri "$api/auth/csrf" -WebSession $session
    $csrf = $csrfResponse.Content | ConvertFrom-Json
    Assert-True ($csrf.token -and $csrf.headerName -eq "X-CSRF-TOKEN") "CSRF bootstrap failed."

    $csrfRejected = $false
    try {
        Invoke-JsonRequest -Uri "$api/auth/login" -Method POST -WebSession $session -Body @{
            email = $CandidateEmail; password = $CandidatePassword
        } | Out-Null
    } catch {
        $csrfRejected = $_.Exception.Response.StatusCode.value__ -eq 403
    }
    Assert-True $csrfRejected "A cookie-capable state-changing request without CSRF was not rejected."

    $csrfHeader = @{ $csrf.headerName = $csrf.token }
    $loginResponse = Invoke-JsonRequest -Uri "$api/auth/login" -Method POST -Headers $csrfHeader -WebSession $session -Body @{
        email = $CandidateEmail; password = $CandidatePassword
    }
    $login = $loginResponse.Content | ConvertFrom-Json
    Assert-True ($login.accessToken -and $login.session.user.role -eq "CANDIDATE") "Candidate login/token issuance failed."
    $refreshCookie = $session.Cookies.GetCookies([uri]"$api/auth/refresh") | Where-Object Name -eq "refresh_token"
    Assert-True ($null -ne $refreshCookie -and $refreshCookie.HttpOnly -eq $true) "HttpOnly refresh cookie was not issued."
    $refreshCookieValue = $refreshCookie.Value

    $csrfResponse = Invoke-JsonRequest -Uri "$api/auth/csrf" -WebSession $session
    $csrf = $csrfResponse.Content | ConvertFrom-Json
    $csrfHeader = @{ $csrf.headerName = $csrf.token }

    $bearer = @{ Authorization = "Bearer $($login.accessToken)" }
    $me = (Invoke-JsonRequest -Uri "$api/auth/me" -Headers $bearer -WebSession $session).Content | ConvertFrom-Json
    Assert-True ($me.user.email -eq $CandidateEmail) "Bearer-authenticated session lookup failed."

    $refreshHeaders = @{ $csrf.headerName = $csrf.token }
    $refresh = (Invoke-JsonRequest -Uri "$api/auth/refresh" -Method POST -Headers $refreshHeaders -WebSession $session).Content | ConvertFrom-Json
    $rotatedRefreshCookie = $session.Cookies.GetCookies([uri]"$api/auth/refresh") | Where-Object Name -eq "refresh_token"
    Assert-True ($refresh.accessToken -and $rotatedRefreshCookie.Value -ne $refreshCookieValue) "Refresh-cookie rotation failed."
    $bearer = @{ Authorization = "Bearer $($refresh.accessToken)" }

    $cvs = (Invoke-JsonRequest -Uri "$api/cvs?sort=uploadedAt,desc" -Headers $bearer -WebSession $session).Content | ConvertFrom-Json
    $seedCv = $cvs.items | Where-Object primary | Select-Object -First 1
    Assert-True ($null -ne $seedCv) "The local seed candidate has no primary CV."
    Invoke-WebRequest -Uri "$api/cvs/$($seedCv.id)/download" -Headers $bearer -WebSession $session -OutFile $downloadPath -UseBasicParsing | Out-Null
    $signature = [System.IO.File]::ReadAllBytes($downloadPath)[0..4]
    Assert-True ([System.Text.Encoding]::ASCII.GetString($signature) -eq "%PDF-") "Authenticated CV download was not a PDF."

    $curlHeaders = @("Authorization: Bearer $($refresh.accessToken)", "$($csrf.headerName): $($csrf.token)")
    $uploadOutput = & curl.exe --silent --show-error --fail-with-body `
        --cookie ((($session.Cookies.GetCookies([uri]$api) | ForEach-Object { "$($_.Name)=$($_.Value)" }) -join "; ")) `
        --header $curlHeaders[0] --header $curlHeaders[1] --form "file=@$downloadPath;type=application/pdf" "$api/cvs"
    if ($LASTEXITCODE -ne 0) { throw "Multipart CV upload failed." }
    $uploaded = $uploadOutput | ConvertFrom-Json
    $uploadedCvId = $uploaded.id
    Assert-True ($uploaded.originalFilename -eq "seed-cv.pdf") "Uploaded CV metadata was not returned."

    $deadline = (Get-Date).AddSeconds($AnalysisWaitSeconds)
    $analysis = $null
    do {
        Start-Sleep -Milliseconds 500
        $analysis = (Invoke-JsonRequest -Uri "$api/cvs/$uploadedCvId/analysis" -Headers $bearer -WebSession $session).Content | ConvertFrom-Json
    } while ($analysis.latest.status -in @("PENDING", "PROCESSING") -and (Get-Date) -lt $deadline)
    Assert-True ($analysis.latest.status -eq "FAILED") "Offline AI did not settle to a safe failed analysis state."
    Assert-True ($analysis.latest.failure.code -in @("PROVIDER_UNAVAILABLE", "PROVIDER_TIMEOUT")) "Offline AI returned an unexpected failure code."

    $profile = Invoke-JsonRequest -Uri "$api/candidates/me" -Headers $bearer -WebSession $session
    $jobs = Invoke-JsonRequest -Uri "$api/jobs" -WebSession $session
    Assert-True ($profile.StatusCode -eq 200 -and $jobs.StatusCode -eq 200) "Non-AI profile or job access failed while AI was unavailable."

    Write-Host "PASS DELIV-INT-01 frontend deep links, same-origin proxy, and direct backend URL"
    Write-Host "PASS DELIV-INT-02 CORS, CSRF, access/refresh tokens, upload, and download"
    Write-Host "PASS DELIV-INT-03 offline AI failure isolation and non-AI API usability"
} finally {
    if ($uploadedCvId) {
        try {
            $cleanupCsrf = (Invoke-JsonRequest -Uri "$api/auth/csrf" -WebSession $session).Content | ConvertFrom-Json
            $cleanupHeaders = @{
                Authorization = $bearer.Authorization
                $cleanupCsrf.headerName = $cleanupCsrf.token
            }
            Invoke-JsonRequest -Uri "$api/cvs/${uploadedCvId}?version=0" -Method DELETE -Headers $cleanupHeaders -WebSession $session | Out-Null
        } catch { Write-Warning "Could not remove smoke-test CV $uploadedCvId`: $($_.Exception.Message)" }
    }
    if (Test-Path -LiteralPath $temporaryDirectory) {
        Remove-Item -LiteralPath $temporaryDirectory -Recurse -Force
    }
}
