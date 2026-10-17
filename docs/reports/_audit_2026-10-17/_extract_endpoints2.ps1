$files = Get-ChildItem -Recurse -Filter "*Controller.java" -Path "D:\HMS-SaaS\backend\src\main\java"
$out = New-Object System.Collections.ArrayList
foreach ($f in $files) {
  $lines = Get-Content $f.FullName
  $content = $lines -join "`n"
  # class-level mapping may be array
  $classBases = @()
  $cm = [regex]::Match($content, '@RequestMapping\s*\(\s*\{([^}]+)\}')
  if ($cm.Success) {
    foreach ($mm in [regex]::Matches($cm.Groups[1].Value, '"([^"]+)"')) { $classBases += $mm.Groups[1].Value }
  } else {
    $cm2 = [regex]::Match($content, '@RequestMapping\s*\(\s*(?:value\s*=\s*)?(?:\{)?\s*"([^"]+)"')
    if ($cm2.Success) { $classBases += $cm2.Groups[1].Value } else { $classBases += "" }
  }
  for ($i=0; $i -lt $lines.Count; $i++) {
    $l = $lines[$i]
    $mm = [regex]::Match($l, '@(Get|Post|Put|Patch|Delete)Mapping')
    if ($mm.Success) {
      $verb = $mm.Groups[1].Value.ToUpper()
      $paths = @()
      $arr = [regex]::Match($l, 'Mapping\s*\(\s*\{([^}]+)\}')
      if ($arr.Success) {
        foreach ($pm in [regex]::Matches($arr.Groups[1].Value, '"([^"]*)"')) { $paths += $pm.Groups[1].Value }
      } else {
        $pm = [regex]::Match($l, 'Mapping\s*\(\s*(?:value\s*=\s*|path\s*=\s*)?"([^"]*)"')
        if ($pm.Success) { $paths += $pm.Groups[1].Value } else { $paths += "" }
      }
      $methodName = ""
      for ($j=$i; $j -lt [Math]::Min($i+12, $lines.Count); $j++) {
        $fn = [regex]::Match($lines[$j], 'public\s+[\w\.<>,\s]+\s+(\w+)\s*\(')
        if ($fn.Success) { $methodName = $fn.Groups[1].Value; break }
      }
      foreach ($cb in $classBases) {
        foreach ($pth in $paths) {
          $full = $cb + $pth
          if ($full -eq "") { $full = "/" }
          [void]$out.Add("$($f.Name)|$verb|$full|$methodName|$($i+1)")
        }
      }
    }
  }
}
$out | Sort-Object -Unique | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_endpoints_raw.txt" -Encoding utf8
Write-Output "Total endpoint mappings (expanded): $($out.Count)"
Write-Output "Unique path+verb: $(($out | ForEach-Object { $p=$_.Split('|'); "$($p[1]) $($p[2])" } | Sort-Object -Unique).Count)"
