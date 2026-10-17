function Canon($p) {
  $x = $p -replace '\$\{[^}]+\}', '{}'
  $x = $x -replace '\{[^}]+\}', '{}'
  return $x
}
function Norm-FePath($path) {
  if ($path.StartsWith("/api/v1")) { return $path }
  if ($path.StartsWith("/api/")) { return $path }
  if ($path.StartsWith("/")) { return "/api/v1" + $path }
  return "/api/v1/" + $path
}
# Backend canonical map: "VERB {}path" -> list of original
$beMap = @{}
$beList = New-Object System.Collections.ArrayList
foreach ($l in Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_endpoints_raw.txt") {
  $sp=$l.Split('|'); $v=$sp[1]; $p=$sp[2]
  $c = Canon $p
  $k = "$v $c"
  if (-not $beMap.ContainsKey($k)) { $beMap[$k] = New-Object System.Collections.ArrayList }
  [void]$beMap[$k].Add($p)
  [void]$beList.Add(@($v,$c,$sp[0],$p))
}
# Frontend canonical
$feRows = @{}
foreach ($l in Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_frontend_calls_clean.txt") {
  $p=$l.Split('|'); $v=$p[0]; $path=$p[1]; $ctx=$p[2]
  if ($v -eq "FETCH") { $v="GET" }
  if ($path -eq "token") { continue }
  $np = Norm-FePath $path
  $c = Canon $np
  $feRows["$v|$c|$ctx"] = $path
}
# classify
$used=@(); $partialMatch=@(); $noMatch=@()
foreach ($k in $feRows.Keys) {
  $parts = $k.Split('|'); $v=$parts[0]; $c=$parts[1]; $ctx=$parts[2]
  $key = "$v $c"
  if ($beMap.ContainsKey($key)) { $used += "$v|$($feRows[$k])|$ctx" }
  else {
    # any verb same path?
    $other=@()
    foreach ($bv in @("GET","POST","PUT","PATCH","DELETE")) {
      if ($beMap.ContainsKey("$bv $c")) { $other += "$bv" }
    }
    if ($other.Count -gt 0) { $partialMatch += "$v|$($feRows[$k])|$ctx|path_exists_for: $($other -join '/')" }
    else { $noMatch += "$v|$($feRows[$k])|$ctx" }
  }
}
Write-Output "Frontend call sites resolved to backend: $($used.Count)"
Write-Output "Frontend calls with path match but wrong verb (METHOD_MISMATCH): $($partialMatch.Count)"
Write-Output "Frontend calls with NO backend path (FRONTEND_ONLY): $($noMatch.Count)"
$partialMatch | Sort-Object -Unique | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_fe_method_mismatch.txt" -Encoding utf8
$noMatch | Sort-Object -Unique | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_fe_frontend_only.txt" -Encoding utf8
Write-Output "=== METHOD MISMATCH ==="; $partialMatch | Sort-Object -Unique
Write-Output "=== FRONTEND_ONLY / NO PATH ==="; $noMatch | Sort-Object -Unique