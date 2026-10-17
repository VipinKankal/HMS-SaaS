function Norm-FePath($path) {
  if ($path.StartsWith("/api/v1")) { return $path }
  if ($path.StartsWith("/api/")) { return $path }
  if ($path.StartsWith("/")) { return "/api/v1" + $path }
  return "/api/v1/" + $path
}
$feStatic = @{}
$feDyn = New-Object System.Collections.ArrayList
foreach ($l in Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_frontend_calls_clean.txt") {
  $p = $l.Split('|'); $v = $p[0]; $path = $p[1]; $ctx = $p[2]
  if ($v -eq "FETCH") { $v = "GET" }
  if ($path -eq "token") { continue }
  $np = Norm-FePath $path
  if ($np.Contains('${')) {
    $ph = $np -replace '\$\{[^}]+\}', 'PH_DYN_PH'
    $rx = [regex]::Escape($ph)
    $rx = $rx.Replace('PH_DYN_PH', '[^/]+')
    [void]$feDyn.Add(@($v, $rx, $ctx, $path))
  } else {
    $feStatic["$v $np"] = $ctx
  }
}
$out = New-Object System.Collections.ArrayList
foreach ($l in Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_endpoints_raw.txt") {
  $sp = $l.Split('|')
  $file = $sp[0]; $verb = $sp[1]; $bpath = $sp[2]
  if ($bpath -eq "") { $bpath = "/" }
  $key = "$verb $bpath"
  $cls = "BACKEND_ONLY"; $ev = ""
  if ($feStatic.ContainsKey($key)) { $cls = "USED_AND_CONNECTED"; $ev = $feStatic[$key] }
  else {
    foreach ($d in $feDyn) {
      if ($d[0] -eq $verb -and [regex]::IsMatch($bpath, "^$($d[1])$")) {
        $cls = "USED_AND_CONNECTED"; $ev = $d[2]; break
      }
    }
  }
  [void]$out.Add("$file|$verb|$bpath|$cls|$ev")
}
$out | Sort-Object -Unique | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_api_usage_matrix.txt" -Encoding utf8
$m = Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_api_usage_matrix.txt"
$total = $m.Count
$used = ($m | Where-Object { ($_ -split '\|')[3] -eq "USED_AND_CONNECTED" }).Count
Write-Output "total=$total used=$used backend_only=$($total-$used)"