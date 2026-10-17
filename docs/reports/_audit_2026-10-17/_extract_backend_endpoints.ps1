$files = Get-ChildItem -Recurse -Filter "*Controller.java" -Path "D:\HMS-SaaS\backend\src\main\java"
$out = New-Object System.Collections.ArrayList
foreach ($f in $files) {
  $lines = Get-Content $f.FullName
  $content = $lines -join "`n"
  $classBase = ""
  $cm = [regex]::Match($content, '@RequestMapping\s*\(\s*(?:value\s*=\s*)?"([^"]+)"')
  if ($cm.Success) { $classBase = $cm.Groups[1].Value }
  # iterate lines, track pending annotations
  $pendingMethod = $null
  $pendingPath = $null
  for ($i=0; $i -lt $lines.Count; $i++) {
    $l = $lines[$i]
    $mm = [regex]::Match($l, '@(Get|Post|Put|Patch|Delete)Mapping')
    if ($mm.Success) {
      $verb = $mm.Groups[1].Value.ToUpper()
      $pm = [regex]::Match($l, 'Mapping\s*\(\s*(?:value\s*=\s*|path\s*=\s*)?"([^"]*)"')
      $path = if ($pm.Success) { $pm.Groups[1].Value } else { "" }
      # method name: search forward
      $methodName = ""
      for ($j=$i; $j -lt [Math]::Min($i+12, $lines.Count); $j++) {
        $fn = [regex]::Match($lines[$j], 'public\s+[\w\.<>,\s]+\s+(\w+)\s*\(')
        if ($fn.Success) { $methodName = $fn.Groups[1].Value; break }
      }
      $full = $classBase + $path
      if ($full -eq "") { $full = "/" }
      [void]$out.Add("$($f.Name)|$verb|$full|$methodName|$($i+1)")
    }
  }
}
$out | Sort-Object -Unique | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_endpoints_raw.txt" -Encoding utf8
Write-Output "Total endpoint mappings (robust): $($out.Count)"
