$files = Get-ChildItem -Recurse -File -Include "*.js","*.jsx","*.ts","*.tsx" -Path "D:\HMS-SaaS\frontend\src"
$patterns = @(
  '\.(get|post|put|patch|delete)\s*\(\s*[`"'']([^`"'']+)[`"'']',
  '\b(fetch)\s*\(\s*[`"'']([^`"'']+)[`"'']'
)
$out = New-Object System.Collections.ArrayList
foreach ($f in $files) {
  $content = Get-Content $f.FullName -Raw
  $rel = $f.FullName.Replace("D:\HMS-SaaS\frontend\src\","")
  foreach ($pt in $patterns) {
    foreach ($m in [regex]::Matches($content, $pt)) {
      $verb = $m.Groups[1].Value.ToUpper()
      if ($verb -eq "FETCH") { $verb = "FETCH" }
      $path = $m.Groups[2].Value
      [void]$out.Add("$verb|$path|$rel")
    }
  }
}
$out | Sort-Object -Unique | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_frontend_calls_clean.txt" -Encoding utf8
Write-Output "clean frontend call sites: $($out.Count)"
Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_frontend_calls_clean.txt"