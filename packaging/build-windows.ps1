# ============================================================================
# Jone Windows 打包脚本
#
# 产出（dist/）：
#   Jone-<version>.msi                            jpackage + WiX 3.14 安装包
#   Jone-<version>-windows-x64-portable.zip       免安装便携版（app-image）
#   SHA256SUMS.txt                                两个产物的 SHA256
#
# 用法：在普通 PowerShell 窗口、项目根目录或任意目录执行
#       powershell -ExecutionPolicy Bypass -File .\packaging\build-windows.ps1
#
# 依赖：
#   - 项目内 envs/jdk（JDK 25，自带 jpackage）与 envs/maven
#   - WiX 3.14 二进制，自动下载到 envs/wix（不全局安装）
#   - 首次下载与 Maven 依赖需要联网
# 脚本只写项目目录与 dist，不写系统环境变量、不安装任何东西。
# ============================================================================

$ErrorActionPreference = 'Stop'
$项目根 = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $项目根

if (-not (Test-Path -LiteralPath (Join-Path $项目根 'env.ps1'))) {
    throw "找不到 env.ps1：$项目根"
}
. (Join-Path $项目根 'env.ps1') -Quiet

$pom = [xml](Get-Content -LiteralPath (Join-Path $项目根 'pom.xml') -Raw -Encoding UTF8)
$版本 = [string]$pom.project.version
$javaOptions = @(
    '-Dfile.encoding=UTF-8',
    '-Dstdout.encoding=UTF-8',
    '-Dstderr.encoding=UTF-8',
    '--enable-native-access=ALL-UNNAMED',
    '-XX:-UsePerfData'
)

Write-Host "【1/4】Maven 打包 Jone $版本（GUI fat jar + CLI jar）……" -ForegroundColor Cyan
& mvn -B -ntp -DskipTests package
if ($LASTEXITCODE -ne 0) { throw "Maven package 失败，退出码 $LASTEXITCODE" }

$guiJar = Join-Path $项目根 'target\Jone-gui.jar'
if (-not (Test-Path -LiteralPath $guiJar)) { throw "未找到 $guiJar" }

$input = Join-Path $项目根 'target\jpackage-input'
if (Test-Path -LiteralPath $input) { Remove-Item -LiteralPath $input -Recurse -Force }
New-Item -ItemType Directory -Path $input -Force | Out-Null
Copy-Item -LiteralPath $guiJar -Destination (Join-Path $input 'Jone-gui.jar')

$jpackage = Join-Path $项目根 'envs\jdk\bin\jpackage.exe'
if (-not (Test-Path -LiteralPath $jpackage)) { throw "未找到 JDK 的 jpackage.exe：$jpackage" }
$dist = Join-Path $项目根 'dist'
New-Item -ItemType Directory -Path $dist -Force | Out-Null
$temp = Join-Path $项目根 'target\jpackage-temp'
if (Test-Path -LiteralPath $temp) { Remove-Item -LiteralPath $temp -Recurse -Force }
$appImageRoot = Join-Path $项目根 'dist\app-image'
if (Test-Path -LiteralPath $appImageRoot) { Remove-Item -LiteralPath $appImageRoot -Recurse -Force }

Write-Host '【2/4】jpackage 生成免安装 app-image……' -ForegroundColor Cyan
$appArgs = @(
    '--type', 'app-image', '--name', 'Jone', '--app-version', $版本,
    '--vendor', 'JesseMaple', '--description', 'Jone 配置文件转换工具',
    '--input', $input, '--main-jar', 'Jone-gui.jar', '--main-class', 'com.jone.Launcher',
    '--dest', $appImageRoot, '--temp', $temp
)
foreach ($opt in $javaOptions) { $appArgs += @('--java-options', $opt) }
& $jpackage @appArgs
if ($LASTEXITCODE -ne 0) { throw "jpackage app-image 失败，退出码 $LASTEXITCODE" }

$appDir = Join-Path $appImageRoot 'Jone'
if (-not (Test-Path -LiteralPath (Join-Path $appDir 'Jone.exe'))) { throw 'app-image 未生成 Jone.exe' }
foreach ($临时 in @('data', 'test-shot')) {
    $候选 = Join-Path $appDir $临时
    if (Test-Path -LiteralPath $候选) { Remove-Item -LiteralPath $候选 -Recurse -Force }
}

$便携说明 = @"
Jone $版本 便携版（Windows x64）
================================

1. 双击 Jone.exe 运行。不需要安装、不需要管理员权限、不写系统注册表。
2. 这是绿色便携文件夹，请把整个文件夹放在可写位置（例如 D:\Tools\Jone），不要只复制 Jone.exe。
3. 首次启动会在 Jone.exe 同目录创建 data\：
   - data\config.json  应用配置（主题、上次页面、窗口尺寸等）
   - data\tmp\          应用临时文件
   - data\cache\        JavaFX 本地库缓存
   这些数据随文件夹移动，删除 data\ 即可恢复默认配置。
4. 若把文件夹放到只读目录（例如 Program Files），程序会自动回退到 %LOCALAPPDATA%\Jone。
5. 更新程序时只需替换 app\、runtime\ 和 Jone.exe，保留 data\ 即可保留配置。

程序版本：$版本
"@
[IO.File]::WriteAllText((Join-Path $appDir 'README-便携版.txt'), $便携说明, [Text.UTF8Encoding]::new($true))

$zip = Join-Path $dist "Jone-$版本-windows-x64-portable.zip"
if (Test-Path -LiteralPath $zip) { Remove-Item -LiteralPath $zip -Force }
Write-Host '【3/4】压缩便携版 zip……' -ForegroundColor Cyan
Compress-Archive -LiteralPath $appDir -DestinationPath $zip -CompressionLevel Optimal

Write-Host '【4/4】WiX + jpackage 生成 MSI 安装包……' -ForegroundColor Cyan
$wixDir = Join-Path $项目根 'envs\wix'
if (-not (Test-Path -LiteralPath (Join-Path $wixDir 'candle.exe'))) {
    $wixZip = Join-Path $项目根 'envs\download\wix314-binaries.zip'
    New-Item -ItemType Directory -Path (Split-Path -Parent $wixZip) -Force | Out-Null
    Write-Host '        下载 WiX 3.14 二进制到 envs/wix（约 41 MB）……' -ForegroundColor Yellow
    Invoke-WebRequest -Uri 'https://github.com/wixtoolset/wix3/releases/download/wix3141rtm/wix314-binaries.zip' -OutFile $wixZip -UseBasicParsing
    if (Test-Path -LiteralPath $wixDir) { Remove-Item -LiteralPath $wixDir -Recurse -Force }
    Expand-Archive -LiteralPath $wixZip -DestinationPath $wixDir -Force
}
if (-not (Test-Path -LiteralPath (Join-Path $wixDir 'candle.exe'))) { throw 'WiX 准备失败：未找到 candle.exe' }
$env:PATH = "$wixDir;$env:PATH"
$env:WIX = $wixDir

$msi = Join-Path $dist "Jone-$版本.msi"
if (Test-Path -LiteralPath $msi) { Remove-Item -LiteralPath $msi -Force }
# app-image 构建可能留下非空的临时目录，而 jpackage 要求 --temp 是不存在或空目录；
# 所以 MSI 构建前删掉它，让 jpackage 自行创建。
if (Test-Path -LiteralPath $temp) { Remove-Item -LiteralPath $temp -Recurse -Force }
$msiArgs = @(
    '--type', 'msi', '--name', 'Jone', '--app-version', $版本,
    '--vendor', 'JesseMaple', '--description', 'Jone 配置文件转换工具',
    '--input', $input, '--main-jar', 'Jone-gui.jar', '--main-class', 'com.jone.Launcher',
    '--dest', $dist, '--temp', $temp,
    '--win-dir-chooser', '--win-menu', '--win-menu-group', 'Jone',
    '--win-shortcut', '--win-per-user-install',
    '--win-upgrade-uuid', 'e9842b24-a2e1-436c-97f5-6d061a1f2b75'
)
foreach ($opt in $javaOptions) { $msiArgs += @('--java-options', $opt) }
& $jpackage @msiArgs
if ($LASTEXITCODE -ne 0) { throw "jpackage msi 失败，退出码 $LASTEXITCODE" }

if (-not (Test-Path -LiteralPath $msi)) { throw "未找到 MSI：$msi" }

$行 = @()
foreach ($文件 in @($msi, $zip)) {
    $哈希 = (Get-FileHash -LiteralPath $文件 -Algorithm SHA256).Hash.ToLower()
    $名字 = Split-Path -Leaf $文件
    $行 += "$哈希  $名字"
}
[IO.File]::WriteAllText((Join-Path $dist 'SHA256SUMS.txt'), ($行 -join "`n") + "`n", [Text.UTF8Encoding]::new($false))

Write-Host ''
Write-Host '【完成】Windows 发布包已生成：' -ForegroundColor Green
foreach ($文件 in @($msi, $zip, (Join-Path $dist 'SHA256SUMS.txt'))) {
    $大小 = if ((Get-Item -LiteralPath $文件).Length -ge 1MB) {
        '{0:N1} MB' -f ((Get-Item -LiteralPath $文件).Length / 1MB)
    } else { '{0} bytes' -f (Get-Item -LiteralPath $文件).Length }
    Write-Host "        $文件  ($大小)"
}
