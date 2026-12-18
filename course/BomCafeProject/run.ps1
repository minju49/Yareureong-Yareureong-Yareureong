param([switch]$Test,[switch]$NoBrowser,[int]$Port=18785,[string]$HomeDir="")
# 로컬 단일 PC 실습용. 시스템 서비스와 학교 DB는 사용하지 않는다.
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
Set-Location -LiteralPath $PSScriptRoot
$java = Join-Path $PSScriptRoot 'runtime\jre\bin\java.exe'
$base = Join-Path $PSScriptRoot 'runtime\mariadb'
$bin = Join-Path $base 'bin'
if(!(Test-Path -LiteralPath $java) -or !(Test-Path -LiteralPath '.\bomcafe.jar')){
 throw "제출용 ZIP 전체를 압축 해제해 주세요. GitHub 소스는 README의 개발 실행 순서를 따르세요."
}
function Get-BomPort([int]$preferred=0) {
 $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,$preferred)
 try { $listener.Start(); return $listener.LocalEndpoint.Port } finally { $listener.Stop() }
}
if (!$HomeDir) { $HomeDir=Join-Path $env:LOCALAPPDATA 'BomCafeCourse\v1' }
if ($Test) {
 $HomeDir = Join-Path ([IO.Path]::GetTempPath()) ('BomJUnit-'+[guid]::NewGuid().ToString('N'))
 $Port=0
}
$null=New-Item -ItemType Directory -Force -Path $HomeDir
$dir=(Resolve-Path -LiteralPath $HomeDir).Path
$store=Join-Path $dir 'db'
$cfg=Join-Path $dir 'db.local.key'
$log=Join-Path $dir 'server.log'
$stopFile=Join-Path $dir 'stop.request'
$exitCode=0
$lock=$null; $db=$null; $server=$null
try {
 try { $lock=[IO.File]::Open((Join-Path $dir 'in-use.lock'),'OpenOrCreate','ReadWrite','None') }
 catch { throw '이미 열린 봄카페 실행 창을 확인하세요.' }
 if (Test-Path -LiteralPath $stopFile) {Remove-Item -LiteralPath $stopFile}
 try { $Port=Get-BomPort $Port } catch { $Port=Get-BomPort }
 $dbport=Get-BomPort
 while ($dbport -eq $Port) { $dbport=Get-BomPort }
 Write-Host '[1/3] 봄카페 전용 MariaDB 준비 중'
 if (!(Test-Path -LiteralPath $cfg)){
   if(Test-Path -LiteralPath $store){throw "기존 데이터 폴더에서 DB 설정을 찾을 수 없습니다. $dir"}
   [IO.File]::WriteAllText($cfg,([guid]::NewGuid().ToString('N')+[guid]::NewGuid().ToString('N')))
 }
 $secret=[IO.File]::ReadAllText($cfg)
 if(!(Test-Path -LiteralPath (Join-Path $store 'mysql'))){
   & "$bin\mysql_install_db.exe" "--datadir=$store" "--password=$secret" "--port=$dbport" --silent
   if($LASTEXITCODE -ne 0){throw 'DB 초기화 실패. 쓰기 가능한 폴더에 압축을 풀어 주세요.'}
 }
 $opts=@('--no-defaults',('--basedir="'+$base+'"'),('--datadir="'+$store+'"'),"--port=$dbport",'--bind-address=127.0.0.1','--innodb-buffer-pool-size=32M','--max-connections=24','--character-set-server=utf8mb4','--collation-server=utf8mb4_unicode_ci','--console')
 $db=Start-Process -FilePath "$bin\mysqld.exe" -WorkingDirectory $base -ArgumentList $opts -WindowStyle Hidden -PassThru -RedirectStandardError "$dir\maria.log" -RedirectStandardOutput "$dir\maria-out.log"
 $env:MYSQL_PWD=$secret
 $cli=@('--no-defaults','--protocol=TCP','-h127.0.0.1',"-P$dbport",'-uroot','--skip-ssl','--connect-timeout=2','--default-character-set=utf8mb4')
 $ready=$false
 for($i=0;$i -lt 120;$i++){
   if($db.HasExited){throw "DB 시작 실패. $dir\maria.log 확인"}
   $tcp=New-Object Net.Sockets.TcpClient
   try{$tcp.Connect('127.0.0.1',$dbport);$ready=$true;break} catch{Start-Sleep -Milliseconds 250} finally{$tcp.Dispose()}
 }
 if(!$ready){throw 'DB 응답 시간 초과'}
 $svc=$secret.Substring(4,36)
 $init="CREATE DATABASE IF NOT EXISTS bom_course CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; CREATE USER IF NOT EXISTS 'bom'@'127.0.0.1' IDENTIFIED BY '$svc'; GRANT SELECT,INSERT,UPDATE,CREATE,REFERENCES,INDEX ON bom_course.* TO 'bom'@'127.0.0.1';"
 & "$bin\mysql.exe" @cli "-e" $init
 if($LASTEXITCODE -ne 0){throw '과제 DB 연결 실패'}
 $env:MYSQL_PWD=$null
 $env:BOM_PORT="$Port"
 $env:BOM_DB_URL="jdbc:mariadb://127.0.0.1:$dbport/bom_course"
 $env:BOM_DB_USER='bom'; $env:BOM_DB_PASSWORD=$svc
 if($Test){$env:BOM_ADMIN_PASSWORD='Bom2026!'}
 Write-Host '[2/3] Spring Boot 시작 중'
 $server=Start-Process -FilePath $java -WorkingDirectory $PSScriptRoot -ArgumentList @('-Xmx300m','-Dfile.encoding=UTF-8','-jar','bomcafe.jar') -WindowStyle Hidden -PassThru -RedirectStandardOutput $log -RedirectStandardError "$dir\server-err.log"
 $url="http://127.0.0.1:$Port"
 $ready=$false
 for($i=0;$i -lt 100;$i++){
  if($server.HasExited){throw "Spring 시작 실패. $log 확인"}
  try{
   $check=Invoke-RestMethod "$url/api/menu-options" -TimeoutSec 2
   if($check.menus.Count -eq 61) { $ready=$true; break }
  }catch{}
  Start-Sleep -Milliseconds 450
 }
 if(!$ready){throw "메뉴 응답 시간 초과. $log 확인"}
 [IO.File]::WriteAllText((Join-Path $dir 'url.txt'),$url)
 if($Test) {
   Write-Host '[3/3] JUnit 실서버 시험 (별도 MariaDB)'
   $env:BOM_TEST_PORT="$Port"
   & $java '-Dfile.encoding=UTF-8' '-jar' 'test-libs\junit-console.jar' 'execute' '--disable-ansi-colors' '--class-path=test-libs\cases' '--select-class=kr.bomcafe.BomCafeTest' '--fail-if-no-tests' '--details=tree'
   $exitCode=$LASTEXITCODE
 } else {
   Write-Host "[3/3] 준비 완료. 메뉴 61개"
   Write-Host "손님 주문    $url/"
   Write-Host "매장 관리    $url/admin.html"
   if(!$env:BOM_ADMIN_PASSWORD){Write-Host '실습 계정    admin  /  Bom2026!'}
   if(!$NoBrowser){Start-Process "$url/"}
   Write-Host '종료하려면 이 창에서 Enter를 누르세요.'
   if (!$NoBrowser) { $null=Read-Host }
   else {while(!(Test-Path -LiteralPath $stopFile) -and !$server.HasExited){Start-Sleep -Milliseconds 500}}
 }
} catch {
 Write-Host $_.Exception.Message -ForegroundColor Red
 $exitCode=1
} finally {
 if ($server -and !$server.HasExited) { $server.Kill();$null=$server.WaitForExit(5000) }
 if ($db -and !$db.HasExited) {
  $env:MYSQL_PWD=$secret
  try { & "$bin\mysqladmin.exe" @cli --shutdown-timeout=15 shutdown } catch {Write-Host 'DB 종료 대기 중'}
  if(!$db.WaitForExit(16000)){Write-Host 'DB 로그를 확인해 주세요.'; $exitCode=1}
 }
 $env:MYSQL_PWD=$null;$env:BOM_DB_PASSWORD=$null
 if ($lock) { $lock.Dispose() }
 if ($Test -and $dir.StartsWith([IO.Path]::GetTempPath(),[StringComparison]::OrdinalIgnoreCase) -and (Split-Path $dir -Leaf) -match '^BomJUnit-[0-9a-f]{32}$' -and (!$db -or $db.HasExited)) {
   Remove-Item -LiteralPath $dir -Recurse -Force
 }
}
exit $exitCode
