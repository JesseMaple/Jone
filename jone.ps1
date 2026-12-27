# ============================================================================
# Jone 命令行启动器（由 jone.cmd 或直接 .\jone.ps1 调用）
#
# 用户当前目录会被保留：相对输入/输出路径按调用者所在目录解析。
# 需要构建时只在项目根目录临时运行 Maven，构建完立即切回调用者目录。
# ============================================================================

$ErrorActionPreference = 'Stop'

$项目根 = $PSScriptRoot

# 只有点源后变量才留在当前进程；-Quiet 让 env.ps1 不打印环境摘要，保持 CLI 输出干净。
. (Join-Path $项目根 'env.ps1') -Quiet

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    Write-Host '【错误】Jone 便携环境未就绪，请先在项目根目录执行 . .\env.ps1 查看日志。' -ForegroundColor Red
    exit 1
}

$jar = Join-Path $项目根 'target\Jone-cli.jar'
$需要构建 = -not (Test-Path -LiteralPath $jar)
if (-not $需要构建) {
    $jar时间 = (Get-Item -LiteralPath $jar).LastWriteTimeUtc
    $源目录 = Join-Path $项目根 'src'
    $修改 = @(Get-ChildItem -LiteralPath $源目录 -Recurse -File -ErrorAction SilentlyContinue |
        Where-Object { $_.LastWriteTimeUtc -gt $jar时间 } | Select-Object -First 1)
    $pom = Get-Item -LiteralPath (Join-Path $项目根 'pom.xml') -ErrorAction SilentlyContinue
    if ($修改.Count -gt 0 -or ($pom -and $pom.LastWriteTimeUtc -gt $jar时间)) {
        $需要构建 = $true
    }
}

if ($需要构建) {
    Push-Location -LiteralPath $项目根
    try {
        & mvn -q -B -DskipTests package
        if ($LASTEXITCODE -ne 0) {
            Write-Host "【错误】构建 Jone 命令行组件失败，退出码 $LASTEXITCODE。" -ForegroundColor Red
            exit $LASTEXITCODE
        }
    } finally {
        Pop-Location
    }
}

if (-not (Test-Path -LiteralPath $jar)) {
    Write-Host "【错误】未找到命令行组件：$jar" -ForegroundColor Red
    exit 1
}

$java程序 = Join-Path $env:JAVA_HOME 'bin\java.exe'
& $java程序 '-Dfile.encoding=UTF-8' '-Dstdout.encoding=UTF-8' '-Dstderr.encoding=UTF-8' -jar $jar @args
exit $LASTEXITCODE
