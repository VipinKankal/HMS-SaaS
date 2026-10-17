$files = Get-ChildItem -Recurse -File -Include "*.js","*.jsx","*.ts","*.tsx" -Path "D:\HMS-SaaS\frontend\src"
$pattern1 = '\.(get|post|put|patch|delete)\s*\(\s*["''`]([^"''`$]+)["''`]'
$pattern2 = '\.(get|post|put|patch|delete)\s*\(\s*`([^`]+)`'
$out = foreach ($f in $files) {
  $content = Get-Content $f.FullName -Raw
  $rel = $f.FullName.Replace("D:\HMS-SaaS\frontend\src\","")
  foreach ($m in [regex]::Matches($content, $pattern1)) {
    "$($m.Groups[1].Value.ToUpper())|$($m.Groups[2].Value)|$rel"
  }
  foreach ($m in [regex]::Matches($content, $pattern2)) {
    "$($m.Groups[1].Value.ToUpper())|DYN:`$($m.Groups[2].Value)|$rel"
  }
}
$out | Sort-Object -Unique | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_frontend_api_calls_raw.txt" -Encoding utf8
Write-Output "Frontend API call sites: $($out.Count)"
