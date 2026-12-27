# ============================================================================
# Jone 便携环境初始化脚本
#
# envs/ 不进入 Git（里面是 JDK、Maven 和依赖缓存，太大且与机器相关）。
# 首次克隆或 envs 不完整时，本脚本会把它们下载到项目自己的 envs/ 目录下：
#   envs/jdk       Eclipse Temurin JDK 25（Adoptium API 提供的最新 GA）
#   envs/maven     Apache Maven 3.10.3
#   envs/m2repo    Maven 依赖仓库（空目录，由 Maven 填充）
#   envs/download  安装包缓存（可删除）
#
# 用法：通常不用直接运行；在项目根目录点源 env.ps1 时会自动调用。
# 只写项目目录，不修改系统环境变量，不写注册表。
# ============================================================================

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$项目根 = $PSScriptRoot
$env目录 = Join-Path $项目根 'envs'
$下载目录 = Join-Path $env目录 'download'

$jdk目录 = Join-Path $env目录 'jdk'
$maven目录 = Join-Path $env目录 'maven'
$仓库目录 = Join-Path $env目录 'm2repo'
$java程序 = Join-Path $jdk目录 'bin\java.exe'
$mvn程序 = Join-Path $maven目录 'bin\mvn.cmd'

$jdk地址 = 'https://api.adoptium.net/v3/binary/latest/25/ga/windows/x64/jdk/hotspot/normal/eclipse'
$maven版本 = '3.10.3'
$maven文件名 = "apache-maven-$maven版本-bin.zip"
$maven地址列表 = @(
    "https://maven.aliyun.com/repository/public/org/apache/maven/apache-maven/$maven版本/$maven文件名",
    "https://dlcdn.apache.org/maven/maven-3/$maven版本/binaries/$maven文件名",
    "https://archive.apache.org/dist/maven/maven-3/$maven版本/binaries/$maven文件名"
)

New-Item -ItemType Directory -Path $下载目录 -Force | Out-Null
if (-not (Test-Path -LiteralPath $仓库目录)) {
    New-Item -ItemType Directory -Path $仓库目录 -Force | Out-Null
}

# 当前环境的 Windows PowerShell 5.1 有时会因为 TLS 连接被重置而让
# Invoke-WebRequest 失败。若用户已有 Python，可以在失败时改用它下载；
# 这只影响下载方式，下载目标仍然在项目 envs 内。
function 下载文件 {
    param([string[]]$地址列表, [string]$目标文件, [string]$说明)
    foreach ($地址 in $地址列表) {
        Write-Host "        正在下载$说明：$地址" -ForegroundColor DarkGray
        try {
            if (Test-Path -LiteralPath $目标文件) { Remove-Item -LiteralPath $目标文件 -Force }
            Invoke-WebRequest -Uri $地址 -OutFile $目标文件 -UseBasicParsing -TimeoutSec 600
            if ((Test-Path -LiteralPath $目标文件) -and ((Get-Item -LiteralPath $目标文件).Length -gt 0)) { return }
        } catch {
            Write-Host "        Invoke-WebRequest 下载失败：$($_.Exception.Message)" -ForegroundColor Yellow
        }

        $python命令 = $null
        if ($env:JONE_PYTHON -and (Test-Path -LiteralPath $env:JONE_PYTHON)) {
            $python命令 = $env:JONE_PYTHON
        } else {
            foreach ($候选 in @('python', 'python3')) {
                $找到 = Get-Command $候选 -ErrorAction SilentlyContinue
                if ($找到) { $python命令 = $找到.Source; break }
            }
        }
        if ($python命令) {
            Write-Host '        改用 Python 的 urllib 重试……' -ForegroundColor Yellow
            # GitHub Release 会拒绝 Python 默认的 User-Agent；这里显式伪装浏览器 UA，
            # 并在连接被重置时用 Range 从已下载的字节继续，避免大文件反复从头下。
            $脚本 = @'
import os, sys, time, urllib.request
url, dest = sys.argv[1], sys.argv[2]
for attempt in range(4):
    size = os.path.getsize(dest) if os.path.exists(dest) else 0
    headers = {"User-Agent": "Mozilla/5.0"}
    if size:
        headers["Range"] = "bytes=%d-" % size
    try:
        req = urllib.request.Request(url, headers=headers)
        with urllib.request.urlopen(req, timeout=30) as response:
            if size and getattr(response, "status", 200) != 206:
                size = 0
            with open(dest, "ab" if size else "wb") as out:
                while True:
                    chunk = response.read(65536)
                    if not chunk:
                        break
                    out.write(chunk)
        if os.path.exists(dest) and os.path.getsize(dest) > 0:
            sys.exit(0)
    except Exception as exc:
        print("retry", attempt, type(exc).__name__, flush=True)
        time.sleep(2)
sys.exit(1)
'@
            $脚本文件 = Join-Path $下载目录 '_jone_download.py'
            [IO.File]::WriteAllText($脚本文件, $脚本, [Text.UTF8Encoding]::new($false))
            & $python命令 $脚本文件 $地址 $目标文件
            if ($LASTEXITCODE -eq 0 -and (Test-Path -LiteralPath $目标文件) -and ((Get-Item -LiteralPath $目标文件).Length -gt 0)) { return }
        }
    }
    throw "无法下载$说明。请检查网络，或手动准备 $目标文件 后重新运行 env.ps1。"
}

function 展开并放入 {
    param([string]$压缩包, [string]$临时目录, [string]$目标目录)
    if (Test-Path -LiteralPath $临时目录) { Remove-Item -LiteralPath $临时目录 -Recurse -Force }
    Expand-Archive -LiteralPath $压缩包 -DestinationPath $临时目录 -Force
    $顶层目录 = @(Get-ChildItem -LiteralPath $临时目录 -Directory | Select-Object -First 1)
    if ($顶层目录.Count -ne 1) { throw "压缩包结构异常：$压缩包" }
    if (Test-Path -LiteralPath $目标目录) { Remove-Item -LiteralPath $目标目录 -Recurse -Force }
    Move-Item -LiteralPath $顶层目录[0].FullName -Destination $目标目录
    Remove-Item -LiteralPath $临时目录 -Recurse -Force
}

if (-not (Test-Path -LiteralPath $java程序)) {
    Write-Host '【信息】未找到项目内 JDK，开始下载 Eclipse Temurin JDK 25……' -ForegroundColor Cyan
    $jdk压缩包 = Join-Path $下载目录 'jdk25.zip'
    下载文件 -地址列表 @($jdk地址) -目标文件 $jdk压缩包 -说明 ' JDK 25'
    展开并放入 -压缩包 $jdk压缩包 -临时目录 (Join-Path $下载目录 'jdk-extract') -目标目录 $jdk目录
}

if (-not (Test-Path -LiteralPath $mvn程序)) {
    Write-Host "【信息】未找到项目内 Maven，开始下载 Maven $maven版本……" -ForegroundColor Cyan
    $maven压缩包 = Join-Path $下载目录 $maven文件名
    下载文件 -地址列表 $maven地址列表 -目标文件 $maven压缩包 -说明 ' Maven'
    展开并放入 -压缩包 $maven压缩包 -临时目录 (Join-Path $下载目录 'maven-extract') -目标目录 $maven目录
}

if (-not (Test-Path -LiteralPath (Join-Path $jdk目录 'bin\java.exe'))) { throw 'JDK 初始化失败：未找到 bin\java.exe。' }
if (-not (Test-Path -LiteralPath (Join-Path $maven目录 'bin\mvn.cmd'))) { throw 'Maven 初始化失败：未找到 bin\mvn.cmd。' }

Write-Host '【成功】Jone 便携环境已准备好（位于项目 envs 目录）。' -ForegroundColor Green
