$files = Get-ChildItem -Recurse -Filter "*Controller.java" -Path "D:\HMS-SaaS\backend\src\main\java"
$out = New-Object System.Collections.ArrayList
foreach ($f in $files) {
  $raw = Get-Content $f.FullName -Raw
  $classBases = @()
  $cm = [regex]::Match($raw, '@RequestMapping(?:\s*\(([^)]*)\))?\s*(?:\r?\n\s*)*(?:@[\w\.\(\)"]+\s*)*public\s+class')
  $cm = [regex]::Match($raw, '@RequestMapping\s*\(([^)]*)\)')
  if ($cm.Success) {
    foreach ($q in [regex]::Matches($cm.Groups[1].Value, '"([^"]*)"')) { $classBases += $q.Groups[1].Value }
  }
  if ($classBases.Count -eq 0) { $classBases += "" }

  $entries = New-Object System.Collections.ArrayList
  foreach ($m in [regex]::Matches($raw, '@(Get|Post|Put|Patch|Delete)Mapping(?:\s*\(([^)]*)\))?')) {
    $verb = $m.Groups[1].Value.ToUpper()
    $paths = @(); foreach ($q in [regex]::Matches($m.Groups[2].Value, '"([^"]*)"')) { $paths += $q.Groups[1].Value }
    if ($paths.Count -eq 0) { $paths += "" }
    [void]$entries.Add(@($verb, $paths))
  }
  foreach ($m in [regex]::Matches($raw, '@RequestMapping\s*\(\s*path\s*=\s*\{([^}]*)\}\s*,\s*method\s*=\s*(?:RequestMethod\.)?(\w+)')) {
    $verb = $m.Groups[2].Value.ToUpper()
    $paths = @(); foreach ($q in [regex]::Matches($m.Groups[1].Value, '"([^"]*)"')) { $paths += $q.Groups[1].Value }
    [void]$entries.Add(@($verb, $paths))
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
Write-Output "Source unique path+verb endpoints: $($out.Count)"