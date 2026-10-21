param()
Set-Location -LiteralPath 'D:\HMS-SaaS\backend'
$env:MAVEN_OPTS = '-Xmx2g'
& mvn --batch-mode test `
  '-Dhms.test.jdbc-url=jdbc:postgresql://127.0.0.1:5432/hms_test' `
  '-Dhms.test.jdbc-user=hms_test' `
  '-Dhms.test.jdbc-password=hms_test' `
  *> 'D:\HMS-SaaS\backend\hadmin-test-run.log'
"EXITCODE=$LASTEXITCODE" | Out-File -FilePath 'D:\HMS-SaaS\backend\hadmin-test-run.exit' -Encoding ascii
