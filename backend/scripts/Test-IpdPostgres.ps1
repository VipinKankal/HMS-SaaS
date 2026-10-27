param(
    [string]$Tests = 'IpdPricingPostgresTest,IpdAccommodationCalculatorTest',
    [int]$Port = 55443,
    [string]$LogName = 'ipd-postgres.log'
)
$ErrorActionPreference = 'Stop'
$ipdWorkspace = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$ipdBackend = Join-Path $ipdWorkspace 'backend'
$ipdVerification = Join-Path $ipdWorkspace '.verification-ipd'
$ipdCluster = Join-Path $ipdVerification ('pg-' + [guid]::NewGuid().ToString('N'))
$ipdData = Join-Path $ipdCluster 'data'
$ipdBin = 'C:/Program Files/PostgreSQL/18/bin'
New-Item -ItemType Directory -Path $ipdCluster -Force | Out-Null
[xml]$ipdPom = Get-Content -LiteralPath (Join-Path $ipdBackend 'pom.xml') -Raw
$ipdNs = $ipdPom.DocumentElement.NamespaceURI
$ipdBuild = $ipdPom.project.build
function Set-IpdBuildElement([string]$name, [string]$value) {
    $node = $ipdBuild.SelectSingleNode("*[local-name()='$name']")
    if ($null -eq $node) { $node = $ipdPom.CreateElement($name, $ipdNs); $null = $ipdBuild.AppendChild($node) }
    $node.InnerText = $value.Replace('\','/')
}
Set-IpdBuildElement 'directory' (Join-Path $ipdVerification 'build')
Set-IpdBuildElement 'sourceDirectory' (Join-Path $ipdBackend 'src/main/java')
Set-IpdBuildElement 'testSourceDirectory' (Join-Path $ipdBackend 'src/test/java')
foreach ($resource in @(@('resources','resource','src/main/resources'), @('testResources','testResource','src/test/resources'))) {
    $existing = $ipdBuild.SelectSingleNode("*[local-name()='$($resource[0])']")
    if ($null -ne $existing) { $null = $ipdBuild.RemoveChild($existing) }
    $container = $ipdPom.CreateElement($resource[0], $ipdNs)
    $entry = $ipdPom.CreateElement($resource[1], $ipdNs)
    $directory = $ipdPom.CreateElement('directory', $ipdNs)
    $directory.InnerText = (Join-Path $ipdBackend $resource[2]).Replace('\','/')
    $null = $entry.AppendChild($directory); $null = $container.AppendChild($entry); $null = $ipdBuild.AppendChild($container)
}
$ipdPomPath = Join-Path $ipdVerification 'pom.xml'
$ipdPlugins=$ipdBuild.SelectSingleNode("*[local-name()='plugins']")
if($null -eq $ipdPlugins) { $ipdPlugins=$ipdPom.CreateElement('plugins',$ipdNs);$null=$ipdBuild.AppendChild($ipdPlugins) }
$ipdSurefire=$ipdPlugins.SelectSingleNode("*[local-name()='plugin'][*[local-name()='artifactId']='maven-surefire-plugin']")
if($null -eq $ipdSurefire) {
    $ipdSurefire=$ipdPom.CreateElement('plugin',$ipdNs)
    foreach($pair in @(@('groupId','org.apache.maven.plugins'),@('artifactId','maven-surefire-plugin'))) {
        $ipdElement=$ipdPom.CreateElement($pair[0],$ipdNs);$ipdElement.InnerText=$pair[1];$null=$ipdSurefire.AppendChild($ipdElement)
    }
    $null=$ipdPlugins.AppendChild($ipdSurefire)
}
$ipdSurefireConfig=$ipdSurefire.SelectSingleNode("*[local-name()='configuration']")
if($null -eq $ipdSurefireConfig) { $ipdSurefireConfig=$ipdPom.CreateElement('configuration',$ipdNs);$null=$ipdSurefire.AppendChild($ipdSurefireConfig) }
$ipdWorkingDirectory=$ipdPom.CreateElement('workingDirectory',$ipdNs);$ipdWorkingDirectory.InnerText=$ipdBackend.Replace('\','/');$null=$ipdSurefireConfig.AppendChild($ipdWorkingDirectory)
$ipdPom.Save($ipdPomPath)
$ipdStarted = $false
function Invoke-IpdPg([string]$tool, [string[]]$arguments) {
    $process = Start-Process -FilePath (Join-Path $ipdBin $tool) -ArgumentList $arguments -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $ipdCluster "$tool.out") -RedirectStandardError (Join-Path $ipdCluster "$tool.err")
    $null = $process.Handle; $process.WaitForExit(); $process.Refresh()
    if ($process.ExitCode -ne 0) { throw "$tool failed; inspect $ipdCluster" }
}
try {
    Invoke-IpdPg 'initdb.exe' @('-D',$ipdData,'-U','hms_test','-A','trust','--encoding=UTF8','--locale=C')
    Invoke-IpdPg 'pg_ctl.exe' @('-D',$ipdData,'-l',(Join-Path $ipdCluster 'postgres.log'),'-o',"`"-p $Port -h 127.0.0.1`"",'-w','start')
    $ipdStarted = $true
    Invoke-IpdPg 'createdb.exe' @('-w','-h','127.0.0.1','-p',"$Port",'-U','hms_test','hms_test')
    & mvn -f $ipdPomPath -o '-Daether.syncContext.named.factory=noop' "-Dhms.test.jdbc-url=jdbc:postgresql://127.0.0.1:$Port/hms_test" "-Dtest=$Tests" test *> (Join-Path $ipdVerification $LogName)
    $ipdExit = $LASTEXITCODE
} finally {
    if ($ipdStarted) { Invoke-IpdPg 'pg_ctl.exe' @('-D',$ipdData,'-m','fast','-w','stop') }
}
exit $ipdExit
