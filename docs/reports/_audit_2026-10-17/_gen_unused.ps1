$dir = "D:\HMS-SaaS\docs\reports\_audit_2026-10-17"
$all = Get-Content "$dir\_backend_api_usage_matrix.txt"
$bo = $all | Where-Object { $_ -notmatch "USED_AND_CONNECTED" }
$byCtrl = $bo | Group-Object { ($_.Split('|')[0]) }

$sb = New-Object System.Text.StringBuilder
function W($t){ [void]$sb.AppendLine($t) }

W '# HMS SaaS - Unused / Unreached Backend APIs'
W ''
W '**Audit date:** 2026-10-17  '
W '**Source of truth:** `_backend_api_usage_matrix.txt` (540 route mappings)  '
W '**Companion:** `HMS-SAAS-ALL-API-COVERAGE-MATRIX.csv` (full machine-readable matrix)'
W ''
W '## Summary'
W ''
W '| Metric | Count |'
W '|---|---|'
W '| Total backend route mappings (path+verb, incl. alias paths) | 540 |'
W '| Reached by a reachable frontend workflow (USED_AND_CONNECTED) | 56 |'
W '| **Not reached by any frontend consumer (this report)** | **484** |'
W '| Intentionally backend-only (inbound webhooks) | 11 |'
W ''
W '> **Important nuance:** "unused" here means *no frontend API consumer was found*. Many of'
W '> these endpoints are legitimately internal (webhooks, portal-session APIs, master-data'
W '> CRUD, SaaS operator APIs) and simply have no UI yet. They are NOT necessarily dead code.'
W ''
W '## Classification legend'
W ''
W '- **INTENTIONALLY_BACKEND_ONLY** - inbound webhook receivers; must never be called by the SPA.'
W '- **BACKEND_ONLY** - valid API with no frontend consumer found (infrastructure, portal, or missing UI).'
W ''
W '## Top unreached modules (by endpoint count)'
W ''
foreach ($g in ($byCtrl | Sort-Object Count -Descending | Select-Object -First 15)) {
  $mod = ($g.Name -replace 'Controller\.java','')
  W ('- {0}: {1}' -f $mod, $g.Count)
}
W ''
W '---'
W ''
W '## Full enumeration by controller'
W ''

foreach ($g in ($byCtrl | Sort-Object Name)) {
  W ("### {0}  ({1})" -f $g.Name, $g.Count)
  W ''
  W '| Method | Path |'
  W '|---|---|'
  foreach ($row in ($g.Group | Sort-Object)) {
    $p = $row.Split('|')
    W ('| {0} | `{1}` |' -f $p[1], $p[2])
  }
  W ''
}

W '---'
W ''
W '## Priority recommendations'
W ''
W '**P2 - likely missing UI for existing features (reachable user need):**'
W '- Patient billing UI exists but calls wrong paths (see Report 4); the real'
W '  `PatientBillController` / `PatientPaymentController` / `PatientRefundController`'
W '  endpoints are unreached. **Wire the frontend to these.**'
W '- Radiology UI calls non-existent `/radiology-orders`; real endpoints live under'
W '  `RadiologyOrderController` / `RadiologyStudyController` / `RadiologyReportController`. **Rewire.**'
W '- OPD queue UI calls `/opd-queue`; real `OpdQueueController` endpoints are unreached. **Rewire.**'
W '- Laboratory workflow/lab-report UI calls `/lab-orders/*`; real endpoints are under'
W '  `LabOrderController` / `LabSampleController` / `LabResultController` / `LabReportController`. **Rewire.**'
W '- Clinical notes/diagnosis: real `ClinicalNoteController` / `DiagnosisController` unreached. **Rewire.**'
W ''
W '**P3 - infrastructure / no UI expected (accept or document):**'
W '- `*WebhookController` (11) - by design.'
W '- `PatientPortalController` / `PortalResourceController` - patient portal UI is placeholder (Report 4).'
W '- Master-data controllers (Gender/BloodGroup/VisitType/AppointmentType/SampleType/...) - reference data;'
W '  frontends often hard-code these; acceptable but consider surfacing in admin UI.'
W '- SaaS operator APIs (`SaasInvoice`/`SaasCoupon`/`SaasPayment`/`SaasRefund`/`SaasReceipt`/`SaasReport`)'
W '  - operator console not built; expected if SaaS ops are manual for now.'
W ''

$sb.ToString() | Out-File "$dir\HMS-SAAS-UNUSED-BACKEND-APIS.md" -Encoding utf8
Write-Output "WROTE HMS-SAAS-UNUSED-BACKEND-APIS.md ($($bo.Count) endpoints enumerated)"