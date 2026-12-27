# Jone Windows 打包

在项目根目录执行：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\packaging\build-windows.ps1
```

也可以只打其中一种产物：

```powershell
# 只打 MSI 安装包（不重建便携 zip / app-image）
powershell -NoProfile -ExecutionPolicy Bypass -File .\packaging\build-windows.ps1 -OnlyMsi

# 只打便携 zip（不检查/下载 WiX，不重建 MSI）
powershell -NoProfile -ExecutionPolicy Bypass -File .\packaging\build-windows.ps1 -OnlyPortable
```

两个开关不能同时指定；都不指定时同时生成两种产物。只打一种时不会删除 `dist/` 中已有的另一种产物，`SHA256SUMS.txt` 会列出 `dist/` 里当前存在的同版本产物。

脚本依次执行：

1. `mvn -B -ntp -DskipTests package`：生成 GUI fat jar `target/Jone-gui.jar` 和 CLI jar `target/Jone-cli.jar`；
2. 默认或 `-OnlyPortable`：`jpackage --type app-image` 生成免安装的 `dist/app-image/Jone/`，清理测试数据、加入 `README-便携版.txt` 并压缩为 `dist/Jone-<version>-windows-x64-portable.zip`；
3. 默认或 `-OnlyMsi`：用 `jpackage --type msi` 和 WiX 3.14 生成 `dist/Jone-<version>.msi`；
4. 生成 `dist/SHA256SUMS.txt`。

## 前置条件

- 项目 `envs/jdk`（JDK 25，自带 `jpackage`）和 `envs/maven`；
- WiX 3.14 二进制放在 `envs/wix`。脚本会在首次缺少时尝试从
  `https://github.com/wixtoolset/wix3/releases/download/wix3141rtm/wix314-binaries.zip`
  下载并解压（约 41MB），不会全局安装 WiX。若 PowerShell 下载失败，可手动下载并解压到 `envs/wix`。
- `dist/` 被 `.gitignore` 排除，打包产物不提交。

## 两个版本的区别

| | MSI 安装包 | 便携 zip |
|---|---|---|
| 是否需要安装 | 是（按用户安装，无需管理员） | 否，解压即可 |
| 快捷方式 / 卸载项 | 创建桌面、开始菜单快捷方式和卸载注册项 | 都没有，不写注册表 |
| 程序位置 | 默认 `%LOCALAPPDATA%\Jone`（per-user MSI） | 解压目录的 `Jone/` |
| 配置/缓存 | 程序目录可写时放 `安装目录\data`，否则回退 `%LOCALAPPDATA%\Jone` | 程序目录下的 `data\`（自包含） |
| 是否内置运行时 | 是 | 是 |

便携版不依赖系统 JDK/Maven，也不向用户的 `.openjfx` 写 JavaFX 本地库缓存；它把 `config.json`、临时文件和 JavaFX/JNA 缓存都放在 `Jone.exe` 旁的 `data/` 中。请把整个文件夹解压到可写位置，不要只复制 `Jone.exe`。

## 打包后自检

- `dist/SHA256SUMS.txt` 核对哈希；
- 便携版直接运行 `Jone.exe`，确认程序目录产生 `data/config.json`；
- MSI 可按用户静默安装/卸载：

```powershell
msiexec /i dist\Jone-<version>.msi /qn /norestart
msiexec /x {product-code} /qn /norestart
```

（product-code 可在“已安装的应用”或卸载注册表项中看到；Jone 1.4.0 为 `{713A0ED6-D360-3003-A86F-3CACF27AAFA4}`。）
