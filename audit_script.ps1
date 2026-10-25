$env:TEMP
$tempDir = $env:TEMP

# Step 1: Save candidate file list
Write-Host "Step 1: Saving candidate file list..."
git ls-tree -r 17295b82 --name-only > "$tempDir\candidate_files.txt"
Write-Host "Saved $(Get-Content "$tempDir\candidate_files.txt" -Count 0).Lines lines"

# Step 2: Filter security/report files
Write-Host "Step 2: Filtering security/report files..."
$securityReport = Get-Content "$tempDir\candidate_files.txt" | Where-Object { $_ -match 'com\\.hms\.(security|roles|report)' }
$securityReport | Write-Output
$securityReport.Count

# Step 3: Non-test Java files
Write-Host "Step 3: Non-test Java files..."
$nonTest = Get-Content "$tempDir\candidate_files.txt" | Where-Object { $_ -match 'com\\.hms\\.' -and $_ -notmatch '/test/' }
$nonTest.Count
$nonTest | Sort-Object | Write-Output

# Step 4: Current backend structure
Write-Host "Step 4: Current backend structure..."
$currentBackend = Get-ChildItem -Path "backend/src/main/java/com/hms" -Recurse -File | ForEach-Object { $_.FullName.Replace("backend/src/main/java/", "") }
$currentBackend.Count
$currentBackend | Sort-Object | Write-Output

# Step 5: Compare - files only in candidate
Write-Host "Step 5: Files only in candidate (not in current backend)..."
$candidateSet = Get-Content "$tempDir\candidate_files.txt" | Where-Object { $_ -match 'com\\.hms\\.' -and $_ -notmatch '/test/' }
$currentSet = $currentBackend
$onlyInCandidate = $candidateSet | Where-Object { $currentSet -notcontains $_ }
Write-Host "Count: $($onlyInCandidate.Count)"
$onlyInCandidate | Sort-Object | Write-Output

# Step 6: Current Git status
Write-Host "Step 6: Current Git status..."
git status --short | Write-Output

Write-Host "AUDIT COMPLETE"