#requires -Version 7.0
$ErrorActionPreference = 'Stop'
$target = (Resolve-Path "$PSScriptRoot/../../../../target").Path
$jar = (Resolve-Path "$target/ai-job-search-cn.jar").Path
$start = [System.Diagnostics.ProcessStartInfo]::new((Get-Command java -CommandType Application).Source)
$work = Join-Path $target ("intent-smoke-" + [guid]::NewGuid())
$start.WorkingDirectory = $work
$start.UseShellExecute = $false
$start.CreateNoWindow = $true
$start.RedirectStandardOutput = $true
$start.RedirectStandardError = $true
# Keep credentials and local Spring overrides out of the smoke process.
$start.Environment.Clear()
if ($env:SystemRoot) { $start.Environment['SystemRoot'] = $env:SystemRoot }
foreach ($argument in @(
    '-XX:-UsePerfData', "-Djava.io.tmpdir=$work", "-Duser.home=$work", '-jar', $jar,
    '--spring.config.location=classpath:/application.yml',
    '--server.address=127.0.0.1', '--server.port=0',
    '--spring.datasource.url=jdbc:h2:mem:intent_smoke',
    '--app.demo.seed-enabled=false', '--app.ai.api-key=',
    '--app.browser.enabled=false', '--app.crawler.online-enabled=false'
)) { $start.ArgumentList.Add($argument) }

$app = $null
New-Item -ItemType Directory -Path $work | Out-Null
try {
    $app = [System.Diagnostics.Process]::Start($start)
    $stderr = $app.StandardError.ReadToEndAsync()
    $timer = [System.Diagnostics.Stopwatch]::StartNew()
    do {
        $line = $app.StandardOutput.ReadLineAsync()
        $remaining = 60000 - [int]$timer.ElapsedMilliseconds
        if ($remaining -le 0 -or !$line.Wait($remaining)) { throw 'JAR 启动超时' }
        if ($null -eq $line.Result) { throw 'JAR 在监听端口前退出，请检查 Java 版本与打包结果' }
    } until ($line.Result -match 'Tomcat started on port (\d+)')

    $request = @{
        Uri = "http://127.0.0.1:$($Matches[1])/api/browser/boss/intent"
        Method = 'Post'
        ContentType = 'application/json; charset=utf-8'
        NoProxy = $true
        MaximumRedirection = 0
        TimeoutSec = 10
        SkipHttpErrorCheck = $true
        StatusCodeVariable = 'status'
    }
    $result = Invoke-RestMethod @request -Body '{"text":"杭州 Java 17 后端岗位，最多１００　个"}'
    if ($status -ne 200 -or $result.query -cne 'Java 17 后端' -or $result.city -ne '杭州' -or
        $result.maxItems -ne 20 -or $result.mode -cne 'LOCAL_RULES' -or $result.requiresManualSearch -ne $true) {
        throw "数量和关键词回归失败 (HTTP $status)"
    }
    $english = Invoke-RestMethod @request -Body '{"text":"Find 5 Java 17 jobs in Shanghai"}'
    if ($status -ne 200 -or $english.query -cne 'Java 17' -or $english.city -ne '上海' -or
        $english.maxItems -ne 5 -or $english.mode -cne 'LOCAL_RULES' -or $english.requiresManualSearch -ne $true) {
        throw "英文前置数量与版本号回归失败 (HTTP $status)"
    }
    $errorResult = Invoke-RestMethod @request -Body '{"text":"杭州找100个岗位"}'
    if ($status -ne 400 -or $errorResult.code -cne 'INTENT_QUERY_REQUIRED') {
        throw "缺少关键词的错误处理回归失败 (HTTP $status)"
    }
} finally {
    if ($app) {
        if (!$app.HasExited) { $app.Kill(); $app.WaitForExit() }
        $app.Dispose()
    }
    $dir = Get-Item -LiteralPath $work
    if ($dir.Parent.FullName -eq $target -and !$dir.LinkType -and $dir.Name -like 'intent-smoke-*') {
        Remove-Item -LiteralPath $dir.FullName -Recurse -Force
    }
}
Write-Output 'PASS 200 LOCAL_RULES 中文上限 20 / 英文前置数量 5，保留 Java 17 / 400 INTENT_QUERY_REQUIRED'
