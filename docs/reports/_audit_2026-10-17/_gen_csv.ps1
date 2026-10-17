$rows = New-Object System.Collections.ArrayList
[void]$rows.Add("Module,HTTP Method,Backend API URL,Controller,Frontend Usage,Frontend Page,Classification,Priority")
$used = Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_api_usage_matrix.txt"
foreach ($l in $used) {
  $p = $l.Split('|')
  $ctrl = $p[0]; $verb = $p[1]; $path = $p[2]; $cls = $p[3]; $ev = $p[4]
  $module = ($ctrl -replace 'Controller\.java','')
  $consumer = if ($ev) { $ev } else { "" }
  if ($cls -eq "USED_AND_CONNECTED") { $classification = "USED_AND_CONNECTED"; $prio = "-" }
  else {
    if ($ctrl -match "Webhook") { $classification = "INTENTIONALLY_BACKEND_ONLY"; $prio = "-" }
    elseif ($path -match "^/api/v1/portal/") { $classification = "BACKEND_ONLY"; $prio = "P2" }
    elseif ($verb -eq "GET") { $classification = "BACKEND_ONLY"; $prio = "P3" }
    else { $classification = "BACKEND_ONLY"; $prio = "P2" }
  }
  [void]$rows.Add("$module,$verb,$path,$ctrl,$consumer,,$classification,$prio")
}
# Add frontend-only rows
foreach ($l in Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_fe_frontend_only.txt") {
  $p = $l.Split('|'); $v=$p[0]; $path=$p[1]; $ctx=$p[2]
  $np = $path; if (-not $np.StartsWith("/api/")) { $np = "/api/v1" + $path }
  [void]$rows.Add("$ctx, $v,$np,(none - not implemented),$ctx,,FRONTEND_ONLY,P0")
}
# Method mismatch rows
foreach ($l in Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_fe_method_mismatch.txt") {
  $p = $l.Split('|'); $v=$p[0]; $path=$p[1]; $ctx=$p[2]; $note=$p[3]
  $np = $path; if (-not $np.StartsWith("/api/")) { $np = "/api/v1" + $path }
  [void]$rows.Add("$ctx,$v,$np,(path exists - see note),$ctx,,METHOD_MISMATCH,P1")
}
$rows | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\HMS-SAAS-ALL-API-COVERAGE-MATRIX.csv" -Encoding utf8
Write-Output "CSV rows: $($rows.Count)"