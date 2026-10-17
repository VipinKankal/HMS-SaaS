$src = Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_endpoints_raw.txt"
$feStatic = @{}
$feDyn = @{}
foreach ($l in Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_frontend_api_calls_raw.txt") {
  $p = $l.Split('|'); $v = $p[0]; $path = $p[1]
  if ($path.StartsWith("DYN:")) {
    $feDyn[$path] = $true
  } else {
    $np = $path
    if ($np.StartsWith("token")) { continue } # query param only
    if (-not $np.StartsWith("/api/v1") -and -not $np.StartsWith("/api/")) { $np = "/api/v1" + $np }
    $feStatic["$v $np"] = $true
  }
}
$out = New-Object System.Collections.ArrayList
foreach ($l in $src) {
  $sp = $l.Split('|')
  $file = $sp[0]; $verb = $sp[1]; $bpath = $sp[2]
  # normalize
  $npath = $bpath
  if ($npath -eq "") { $npath = "/" }
  $key = "$verb $npath"
  $used = "UNKNOWN_DYNAMIC"
  $ev = ""
  if ($feStatic.ContainsKey($key)) {
    $used = "USED_AND_CONNECTED"
    $ev = "static_service_call"
  } else {
    # check dynamic patterns
    $isDyn = $false
    foreach ($dk in $feDyn.Keys) {
      $pat = $dk.Substring(4)
      # simple regex-like: replace ${...} or /.../${id} patterns
      $regex = [regex]::Escape($pat)
      $regex = $regex -replace '\\\$\{[^}]+\\\}', '[^/]+'
      $regex = $regex -replace '\\\$\{id\\\}', '[^/]+'
      $regex = $regex -replace '`[^`]+`', '[^/]+'
      if ([regex]::IsMatch($npath, "^$regex$")) {
        $used = "USED_AND_CONNECTED"
        $isDyn = $true; break
      }
    }
    if ($isDyn) { $ev = "dynamic_template" } else { $ev = "" }
  }
  [void]$out.Add("$file|$verb|$npath|$used|$ev")
}
$out | Sort-Object -Unique | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_api_usage_matrix.txt" -Encoding utf8
$tot = $src.Count
$used = ($out | Where-Object { $_.Split('|')[3] -eq "USED_AND_CONNECTED" }).Count
$backendOnly = ($out | Where-Object { $_.Split('|')[3] -eq "UNKNOWN_DYNAMIC" -and $_.Split('|')[4] -eq "" }).Count
Write-Output "Total src endpoints: $tot; Used: $used; Unclassified (no frontend match): $backendOnly"
