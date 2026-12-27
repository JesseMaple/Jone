# Jone 项目开发与架构规范

> 欢迎你，AI 助手。进入 Jone 仓库时请先读完本文件，并在后续操作中遵守以下约定。

## 一、工作区与环境红线

1. **工作区隔离**：工作区根目录是本文件所在目录（`Jone` 仓库根目录）。只能在这个目录内读取、写入、创建、删除项目文件；不要写入用户目录（如 `C:\Users\...\.m2`）、系统目录或其他磁盘上的无关项目。
2. **系统零污染**：禁止使用 `setx` 或修改注册表、系统/用户级环境变量。环境变量只能在当前终端会话内临时配置，例如通过点源 `env.ps1`。
3. **依赖仓库留在项目内**：Maven 本地仓库由 `.mvn/maven.config` 的 `-Dmaven.repo.local=envs/m2repo` 指定，不得写死某台机器的绝对路径，也不得退回使用 `C:\Users\...\.m2`。
4. **便携环境是生成物**：`envs/` 被 `.gitignore` 排除，不提交到 Git。JDK 25、Maven 3.10.3 和依赖由 `setup-env.ps1` 下载/解压；不要把整个 `envs` 塞进版本库。
5. **大文件确认**：下载任何可能超过 1GB 的大型文件（SDK、模型、数据集等）前，必须先询问用户并得到明确确认。

## 二、目录结构

标准项目已经扁平化，不再套用外层的 `projs/Jone/`：

```text
Jone/
├─ src/com/jone/        源码（JavaFX、转换内核、主题、配置）
├─ tests/               JUnit 测试源码与 PowerShell 自检脚本
├─ test_data/           CSV/JSON/YAML 样例；snapshots 仅本地保留
├─ result/              验收报告（README.md）
├─ .mvn/                项目级 Maven 配置（settings.xml、maven.config）
├─ envs/                本机生成的便携 JDK/Maven/依赖仓库（不入库）
├─ env.ps1              当前会话环境入口；缺失 envs 时自动调用 setup-env.ps1
├─ setup-env.ps1        下载、解压便携 JDK 与 Maven（只写项目目录）
├─ launch-jone.ps1      双击启动逻辑
├─ 启动Jone.cmd          ASCII 引导器
├─ config.json          运行期生成的唯一状态来源（被 .gitignore 排除）
├─ pom.xml
├─ README.md
├─ PRD.md
└─ AGENTS.md
```

## 三、Windows 11 与 PowerShell 适配

1. **禁止使用 Linux 专有命令**：不要使用 `rm -rf`、`curl`、`wget`、`sudo`、`touch` 等；下载用 `Invoke-WebRequest`（若连接被重置可用 Python 的 `urllib`），解压用 `Expand-Archive`，删除用 `Remove-Item`。
2. **不要用 `certutil -urlcache` 下载**：该行为会被 Windows Defender 当作 `Trojan:Win32/Ceprolad.A` 拦截，之前已经实际踩过坑。
3. **脚本编码**：含中文的 `.ps1` 必须是 UTF-8 **带 BOM**（Windows PowerShell 5.1 才不会按 ANSI 误读）；`.cmd`/`.bat` 只保留 ASCII 引导，中文提示统一由 `.ps1` 输出。
4. **执行策略只改当前进程**：`Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass -Force`，不得写注册表。环境脚本必须用 `. .\env.ps1` 点源执行，环境变量才留在当前窗口。
5. **复杂命令优先落 Python 脚本**，但仍只能操作项目内文件；不要碰 C 盘用户目录。

## 四、架构设计与代码质量

1. **模块化与解耦**：UI、转换内核、配置仓库、主题引擎分开；`ConversionService` 对外只接受原生数据类型（`String`、`boolean` 等）并返回纯字符串错误信息，不向 UI 暴露自定义实体。
2. **注释与字符编码**：代码注释、终端输出、错误提示使用中文；所有文本文件使用 UTF-8。
3. **版本唯一来源**：依赖和插件版本在 `pom.xml` 中集中声明；README、PRD、验收报告的版本号必须与 `pom.xml` 同步。
4. **不要硬编码机器路径**：脚本、Maven settings、文档中的命令都使用相对路径或由脚本从项目根推导。
5. **扩展性注释**：预留的后续扩展使用 `《TODO:......》`；需求中明确要求的功能不能用 TODO 跳过。

## 五、交付与验收闭环

1. **终端自救**：命令报错时先分析日志再修复，直到跑通；不要摆烂，也不要误把预期日志当失败。
2. **强制测试**：改动完成后运行 `.\tests\run-tests.ps1` 与 `.\tests\run-ui-checks.ps1`。默认单元测试为 65 项、64 通过、1 项外部目录写入用例按设计跳过；UI 自检 10 项全部通过。不要把“跳过”写成“通过”。
3. **从干净克隆验证**：涉及环境、脚本或依赖的改动，要保证没有 `envs/`、`target/`、`config.json` 的 GitHub 克隆能通过 `env.ps1` 自动初始化后运行。
4. **验收报告**：重大变更后更新 `result/README.md`，包含当前目录、环境启动方式、实际测试输出、已知限制和变更说明。
5. **文档同步**：改了版本、启动命令或环境结构时，同步 README / PRD / 验收报告，不留下过期路径。
