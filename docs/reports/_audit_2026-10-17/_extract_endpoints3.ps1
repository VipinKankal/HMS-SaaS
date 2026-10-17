$files = Get-ChildItem -Recurse -Filter "*Controller.java" -Path "D:\HMS-SaaS\backend\src\main\java"
$out = New-Object System.Collections.ArrayList
foreach ($f in $files) {
  $raw = Get-Content $f.FullName -Raw
  # class-level base paths (may be array)
  $classBases = @()
  $cm = [regex]::Match($raw, '@RequestMapping\s*\(([^)]*)\)')
  if ($cm.Success) {
    foreach ($q in [regex]::Matches($cm.Groups[1].Value, '"([^"]*)"')) { $classBases += $q.Groups[1].Value }
  }
  if ($classBases.Count -eq 0) { $classBases += "" }

  # method mappings: standard ones
  $rxStd = [regex]::Matches($raw, '@(Get|Post|Put|Patch|Delete)Mapping\s*\(([^)]*)\)')
  # method-level @RequestMapping with method= attribute
  $rxReq = [regex]::Matches($raw, '@RequestMapping\s*\(\s*path\s*=\s*\{([^}]*)\}\s*,\s*method\s*=\s*(?:RequestMethod\.)?(\w+)')

  $entries = @()
  foreach ($m in $rxStd) {
    $verb = $m.Groups[1].Value.ToUpper()
    $paths = @()
    foreach ($q in [regex]::Matches($m.Groups[2].Value, '"([^"]*)"')) { $paths += $q.Groups[1].Value }
    if ($paths.Count -eq 0) { $paths += "" }
    $entries += ,@($verb, $paths)
  }
  foreach ($m in $rxReq) {
    $verb = $m.Groups[2].Value.ToUpper()
    $paths = @()
    foreach ($q in [regex]::Matches($m.Groups[1].Value, '"([^"]*)"')) { $paths += $q.Groups[1].Value }
    $entries += ,@($verb, $paths)
  }

  # method names: pair annotations with following public method by scanning
  $lines = Get-Content $f.FullName
  $annIndex = 0
  $annLines = @()
  for ($i=0; $i -lt $lines.Count; $i++) {
    if ($lines[$i] -match '@(Get|Post|Put|Patch|Delete)Mapping' -or ($lines[$i] -match '@RequestMapping' -and $lines[$i] -notmatch 'class')) {
      # find next method name
      $mn = ""
      for ($j=$i; $j -lt [Math]::Min($i+16,$lines.Count); $j++) {
        if ($lines[$j] -match 'public\s+[\w\.<>,\s]+\s+(\w+)\s*\(') { $mn=$Matches[1]; break }
      }
      $annLines += ,@($i+1,$mn)
    } elseif ($lines[$i] -match '@RequestMapping' -and $lines[$i] -match 'class') {
      # class level, skip
    }
  }

  for ($k=0; $k -lt $entries.Count; $k++) {
    $verb = $entries[$k][0]
    $paths = $entries[$k][1]
    $ln = if ($k -lt $annLines.Count) { $annLines[$k][0] } else { 0 }
    $mn = if ($k -lt $annLines.Count) { $annLines[$k][1] } else { "" }
    foreach ($cb in $classBases) {
      foreach ($p in $paths) {
        $full = $cb + $p
        if ($full -eq "") { $full = "/" }
        [void]$out.Add("$($f.Name)|$verb|$full|$mn|$ln")
      }
    }
  }
}
$out | Sort-Object -Unique | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_endpoints_raw.txt" -Encoding utf8
Write-Output "Source endpoints (path-complete): $($out.Count)"
