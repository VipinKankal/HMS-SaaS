$files = Get-ChildItem -Recurse -Filter "*Controller.java" -Path "D:\HMS-SaaS\backend\src\main\java"
$out = New-Object System.Collections.ArrayList
foreach ($f in $files) {
  $raw = Get-Content $f.FullName -Raw
  $classBases = @()
  foreach ($q in [regex]::Matches($raw, '@RequestMapping\s*\(([^)]*)\)')) {
    foreach ($p in [regex]::Matches($q.Groups[1].Value, '"([^"]*)"')) { $classBases += $p.Groups[1].Value }
  }
  if ($classBases.Count -eq 0) { $classBases += "" }

  $entries = New-Object System.Collections.ArrayList
  foreach ($m in [regex]::Matches($raw, '@(Get|Post|Put|Patch|Delete)Mapping(?:\s*\(([^)]*)\))?')) {
    $verb = $m.Groups[1].Value.ToUpper()
    $paths = @(); foreach ($q in [regex]::Matches($m.Groups[2].Value, '"([^"]*)"')) { $paths += $q.Groups[1].Value }
    if ($paths.Count -eq 0) { $paths += "" }
    [void]$entries.Add(@($verb, $paths))
  }
  foreach ($m in [regex]::Matches($raw, '@RequestMapping\s*\(([^)]*)\)')) {
    $inner = $m.Groups[1].Value
    $method = $null
    if ($inner -match 'method\s*=\s*(?:RequestMethod\.)?(\w+)') { $method = $Matches[1].ToUpper() }
    if ($method) {
      $paths = @()
      foreach ($q in [regex]::Matches($inner, 'path\s*=\s*\{([^}]*)\}')) {
        foreach ($qq in [regex]::Matches($q.Groups[1].Value, '"([^"]*)"')) { $paths += $qq.Groups[1].Value }
      }
      if ($paths.Count -eq 0) {
        foreach ($q in [regex]::Matches($inner, '"([^"]*)"')) { $paths += $q.Groups[1].Value }
      }
      [void]$entries.Add(@($method, $paths))
    }
  }
  foreach ($e in $entries) {
    foreach ($cb in $classBases) {
      foreach ($p in $e[1]) {
        $full = $cb + $p
        if ($full -eq "") { $full = "/" }
        [void]$out.Add("$($f.Name)|$($e[0])|$full")
      }
    }
  }
}
$out | Sort-Object -Unique | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_endpoints_raw.txt" -Encoding utf8
Write-Output "Source endpoints: $($out.Count)"
$src = Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_endpoints_raw.txt"
$srcMap = @{}; foreach ($l in $src) { $sp=$l.Split('|'); $srcMap["$($sp[1]) $($sp[2])"]=$true }
$ops = Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_openapi_ops.txt"
$miss=@(); foreach ($l in $ops) { $op=$l.Split('|'); if (-not $srcMap.ContainsKey("$($op[0]) $($op[1])")) { $miss+=$l } }
$miss | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_openapi_not_in_source.txt" -Encoding utf8
Write-Output "OpenAPI not matched: $($miss.Count)"
$miss | Select-Object -First 5
