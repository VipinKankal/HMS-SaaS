function Norm-FePath($path) {
  if ($path.StartsWith("/api/v1")) { return $path }
  if ($path.StartsWith("/api/")) { return $path }
  if ($path.StartsWith("/")) { return "/api/v1" + $path }
  return "/api/v1/" + $path
}
# Build backend patterns (verb + regex where {x} -> [^/]+)
$be = New-Object System.Collections.ArrayList
foreach ($l in Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_endpoints_raw.txt") {
  $sp = $l.Split('|'); $v=$sp[1]; $p=$sp[2]
  $ph = $p -replace '\{[^}]+\}', 'PH_DYN_PH'
  $rx = [regex]::Escape($ph).Replace('PH_DYN_PH', '[^/]+')
  [void]$be.Add(@($v, "^$rx$", $sp[0], $p))
}
$results = New-Object System.Collections.ArrayList
foreach ($l in Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_frontend_calls_clean.txt") {
  $p = $l.Split('|'); $v=$p[0]; $path=$p[1]; $ctx=$p[2]
  if ($v -eq "FETCH") { $v="GET" }
  if ($path -eq "token") { continue }
  $np = Norm-FePath $path
  $matched = $false; $bhits=@()
  foreach ($b in $be) {
    if ($b[0] -eq $v -and [regex]::IsMatch($np, $b[1])) { $matched=$true; $bhits += $b[3] }
  }
  if (-not $matched) {
    # also check any verb to detect METHOD_MISMATCH
    $anyVerb=@()
    foreach ($b in $be) { if ([regex]::IsMatch($np, $b[1])) { $anyVerb += "$($b[0]) $($b[3])" } }
    [void]$results.Add("$v|$np|$ctx|$($anyVerb -join ';')")
  }
}
$results | Sort-Object -Unique | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_frontend_no_backend_match.txt" -Encoding utf8
Write-Output "Frontend calls with no exact backend match: $($results.Count)"