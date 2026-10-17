$src = Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_backend_endpoints_raw.txt"
$srcSet = @{}
foreach ($l in $src) {
  $p = $l.Split('|')
  $key = "$($p[1]) $($p[2])"
  $srcSet[$key] = $l
}
$ops = Get-Content "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_openapi_ops.txt"
$missing = New-Object System.Collections.ArrayList
foreach ($l in $ops) {
  $p = $l.Split('|')
  $path = $p[1]
  $verb = $p[0]
  # normalize braces
  $norm = $path
  $key = "$verb $norm"
  if (-not $srcSet.ContainsKey($key)) {
    # try matching with source paths that have same segments ignoring var names
    [void]$missing.Add($l)
  }
}
$missing | Out-File "D:\HMS-SaaS\docs\reports\_audit_2026-10-17\_openapi_not_in_source.txt" -Encoding utf8
Write-Output "OpenAPI ops not exactly matched in source: $($missing.Count)"
$missing | Select-Object -First 40