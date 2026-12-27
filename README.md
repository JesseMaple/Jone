# Jone - 跨格式配置文件转换工具

![Java](https://img.shields.io/badge/Java-25-orange.svg)
![JavaFX](https://img.shields.io/badge/JavaFX-27.0.1.1-blue.svg)
![Maven](https://img.shields.io/badge/Maven-3.10.3-red.svg)
![License](https://img.shields.io/badge/License-MIT-green.svg)

**Jone** 是一款基于 JavaFX 纯代码构建的现代桌面级配置文件转换工具。它支持 `CSV`、`JSON`、`YAML`、`TOML`、`XML`、`Properties`、`INI` 七种格式互转，拥有完全自定义的无边框现代 UI、丝滑的主题引擎以及极致安全的本地读写能力。

## ✨ 核心特性

- **🎨 纯代码现代化 UI**：拒绝 FXML，完全使用 Java 代码实现无边框窗口、自绘标题栏与动态侧边栏。
- **🌗 动态主题引擎**：内置 5 种预设颜色（DeepSeek 蓝、樱花粉等），支持 RGB 自定义拾色，完美支持“跟随系统深浅色模式”。
- **⚙️ 配置驱动视图**：界面所有状态（主题、窗口尺寸、停留页面）均持久化于 `config.json`，即改即生效。
- **🔄 七种格式转换内核**：支持 CSV、JSON、YAML、TOML、XML、Properties、INI 互转；自动处理 BOM、表头、内嵌逗号与引号；同名文件冲突时自动生成 `_1`、`_2` 后缀。
- **👀 转换前预览**：选中文件后立即显示只读预览，可在表格/树形两种视图间切换，并显示行列数、节点统计与解析错误；解析失败不会开始写入。
- **📂 拖拽、批量与自动识别**：可一次选择多个文件、选择文件夹或把文件/文件夹拖进窗口；按扩展名或文件内容识别源格式，队列中每个文件都有成功/失败/跳过状态。
- **↩️ 覆盖前自动备份**：选择覆盖时先把旧目标保存为 `.jone.bak`；转换成功后界面会出现「撤销覆盖」，可恢复最近一次被覆盖的文件。
- **⬅️ 明确的返回入口**：转换页左上角有「← 返回主页」按钮，按 `Esc` 也能返回；左侧悬停侧边栏依然可用。
- **🛡️ 极致纯净**：便携 JDK 与 Maven 只放在项目 `envs/` 目录中，拒绝污染系统环境变量。

---

## 🧰 环境要求

- Windows 10/11，PowerShell 5.1 或更高版本。
- 首次初始化需要联网：会下载 **Eclipse Temurin JDK 25** 和 **Apache Maven 3.10.3** 到项目自己的 `envs/` 目录。
- 不要求系统预装 JDK 或 Maven，也不修改系统环境变量、注册表或用户目录下的 `.m2`。

| 组件 | 版本 |
|---|---|
| JDK | Eclipse Temurin 25 |
| JavaFX | 27.0.1.1 |
| Maven | 3.10.3 |
| Gson | 2.15.0 |
| SnakeYAML | 2.7 |
| tomlj | 2.2.0（TOML 解析/生成） |
| jSystemThemeDetector | 3.9.1 |
| JUnit Jupiter | 6.1.3（仅测试） |

> `envs/` 和 `config.json` 被 `.gitignore` 排除，所以从 GitHub 克隆后的仓库不包含它们。`envs/` 由 `setup-env.ps1` 自动创建，`config.json` 由应用首次启动时创建。

---

## 🚀 从 GitHub 克隆后运行

```powershell
git clone https://github.com/JesseMaple/Jone.git
Set-Location Jone

# 仅对当前 PowerShell 窗口放开脚本执行限制（不写注册表）
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass -Force

# 点源环境脚本：首次会自动下载便携 JDK 25 和 Maven 3.10.3 到 envs/
# 注意“点 + 空格”：必须点源，当前窗口才会得到 JAVA_HOME / PATH
. .\env.ps1

# 验证环境
mvn -v

# 运行测试
mvn -B -ntp test

# 启动应用
mvn javafx:run
```

首次执行 `. .\env.ps1` 时会自动调用 `setup-env.ps1`，下载 JDK 25 与 Maven，并把依赖放进 `envs\m2repo`。之后再次执行 `. .\env.ps1` 会直接复用，不会重复下载。如果 `envs/` 已存在但缺少关键文件，也会重新补齐。

也可以直接双击项目根目录的 **`启动Jone.cmd`**：它会自动调用 `launch-jone.ps1`，首次同样会先准备环境，然后启动 JavaFX 窗口。

> ⚠️ 请尽量从普通 PowerShell 或资源管理器双击启动。若从受限沙盒/低完整性终端启动，子进程继承低完整性令牌，写入项目外目录会被 Windows 拒绝。启动日志若出现“受限环境”警告，请改用普通窗口。

### 下载失败时

`setup-env.ps1` 先尝试 `Invoke-WebRequest`；如果当前 PowerShell 的 TLS 连接被重置，且系统中有 Python，会自动用 Python 的 `urllib` 重试。也可以用环境变量指定 Python 路径：

```powershell
$env:JONE_PYTHON = 'C:\path\to\python.exe'
. .\env.ps1
```

Maven 中央仓库使用阿里云镜像（只在 `.mvn/settings.xml` 中配置），JitPack 直连。项目本地 Maven 仓库通过 `.mvn/maven.config` 的 `-Dmaven.repo.local=envs/m2repo` 指定，不写死任何机器上的绝对路径。

---

## 🛠️ 项目架构

项目遵循解耦原则：转换服务对外接口只传原生数据类型（`String` / `boolean`）和纯字符串错误信息，不暴露自定义实体。

    src/com/jone
    ├── App.java                  # 应用入口与自动化自检调度器
    ├── config/
    │   └── ConfigStore.java      # Json 读写：点号键、原子落盘
    ├── convert/
    │   ├── ConversionService.java# 转换唯一入口
    │   ├── CsvCodec.java         # CSV 解析器
    │   ├── JsonCodec.java        # JSON 解析器
    │   ├── YamlCodec.java        # YAML 解析器
    │   ├── TomlCodec.java        # TOML 解析/生成（tomlj）
    │   ├── XmlCodec.java         # XML 解析/生成（安全 DOM）
    │   ├── PropertiesCodec.java  # Java Properties 解析/生成
    │   ├── IniCodec.java         # INI 节/键值解析/生成
    │   ├── FlatKeyValues.java    # Properties/INI 共用的扁平键值映射
    │   ├── FormatCatalog.java    # 格式注册表
    │   └── 转换异常.java          # 可预期的转换错误
    ├── theme/
    │   ├── ThemeEngine.java      # 颜色计算引擎（混白、压暗、跟随系统）
    │   └── 系统主题监听.java       # jSystemThemeDetector 包装层
    ├── ui/
    │   ├── 主窗口.java            # 无边框外壳与重建调度
    │   ├── 标题栏.java            # 自绘拖拽与窗口控制
    │   ├── 侧边栏.java            # 动态动画与选中线条
    │   ├── 侧边栏宿主.java         # 12px 感应区与悬停展开/收起
    │   ├── 主页.java              # 动态比例大时钟
    │   ├── 转换页.java            # 格式选择与覆盖弹窗
    │   └── 设置页.java            # RGB 拾色器与系统跟随
    └── util/
        ├── ImageExporter.java    # 截图落盘（自动化视觉验收）
        └── 运行环境诊断.java       # 受限沙盒识别

    tests
    ├── java/com/jone/...         # JUnit 测试源码
    ├── run-tests.ps1             # 一键运行单元测试
    └── run-ui-checks.ps1         # 一键运行 JavaFX 界面自检

    test_data/                    # 配置样例与本地截图（截图不入库）
    result/README.md              # 验收报告
    .mvn/                         # Maven 项目级配置（镜像与本地仓库位置）
    env.ps1                       # 当前会话环境 + 首次自动初始化
    setup-env.ps1                 # 下载便携 JDK / Maven 的初始化脚本
    pom.xml

---

## 👀 转换前预览与七种格式

- **只读预览**：选中文件后，转换页下方立即出现预览（不会写任何输出文件）；在「表格」和「树形」两种视图间切换。
- **摘要信息**：始终显示 `表格 X 行 × Y 列` 以及树形节点数、最大深度；CSV / 对象数组用真实列，对象根节点显示为键/值两列表格。
- **解析错误**：支持所有七种格式的错误信息（例如 `JSON 格式非法：…`、`TOML 格式非法：…`、`INI 格式非法：第 2 行…`）；单文件解析失败时预览区标红并**阻止点击确认后进入写入流程**。批量时解析第一项，其他项失败在队列中逐条显示。
- **支持格式与后缀**：CSV `.csv`、JSON `.json`、YAML `.yaml/.yml`、TOML `.toml`、XML `.xml`、Properties `.properties`、INI `.ini`。
- **TOML**：使用 tomlj 解析/生成；根必须是对象（映射）。CSV 或 JSON 根数组会写成 `items` 数组表（`[[items]]`），回转 CSV 时会自动拆包。
- **XML**：JDK 安全 DOM（禁用 DOCTYPE/外部实体）。为保留 JSON/YAML 的布尔、数字、null 与数组，元素带 `type` 属性；不是合法 XML 名称的键写成 `<entry key="原键名">`。
- **Properties / INI**：嵌套对象用点号键（`server.host`），数组用 `0`、`1` 数字段（`items.0.name`）并可还原；Properties/INI 的值写回时均为字符串（这是这两种格式的语义）。
- **类型边界**：TOML 不支持 null；Properties / INI 要求根是对象或数组（标量无法写入，会返回中文错误）；INI 值不支持换行。

---

## 📂 批量、拖拽与撤销覆盖

- **多选 / 文件夹**：点「选择文件」可多选（按当前源格式过滤）；点「选择文件夹」递归收集其中所有受支持格式的文件并显示队列。
- **拖拽**：把文件或文件夹拖到转换页即可入队；一次拖入多个受支持文件时，逐个自动识别源格式。
- **自动识别**：优先看扩展名；扩展名未知或无扩展名时，按内容探测 XML → JSON → YAML → CSV（如无扩展名的 JSON、`.txt` 中的 JSON、XML）；无扩展名的 TOML/Properties/INI 不会被内容探测，请保留后缀。
- **批量规则**：输出仍在各自源文件所在目录，目标格式统一选；源格式与目标格式相同的文件会被跳过并标记，不会报错中断整批。每个文件的结果（成功 / 失败原因 / 跳过）显示在队列列表和状态栏。
- **覆盖备份**：选「是」覆盖时，先把旧目标另存为 `<目标原路径>.jone.bak`；覆盖成功后可点「撤销覆盖」恢复本次会话最近一次覆盖涉及的文件。备份文件保留在磁盘上，重启后也可手动改名恢复。

---

## 🧪 测试与验收

```powershell
# 单元测试（65 项：64 通过，1 项外部目录写入用例默认按设计跳过）
.\tests\run-tests.ps1

# 界面交互自检（10 项，会真实启动 JavaFX 应用）
.\tests\run-ui-checks.ps1
```

`run-tests.ps1` 等价于激活 `env.ps1` 后执行 `mvn -B -ntp test`。其中“写入任意外部目录”的用例只有显式传入 `-Djone.externalPath=<可写目录>` 才会启用；默认跳过它不会影响其他测试。

界面自检会验证侧边栏 0.2 秒悬停展开、大时钟宽高比例、主题热切换、格式切换持久化、标题栏窗口按钮、覆盖确认弹窗、“不覆盖生成序号”转换链、批量拖入/源格式自动识别/覆盖备份/撤销、从转换页点「返回主页」回到主页，以及预览表格/树形切换、行列摘要、解析错误与 TOML 可选。

验收报告在 [result/README.md](result/README.md)。本地验收截图生成于 `test_data/snapshots/`，该目录被忽略，不随仓库上传。

---

## 🖼️ 界面预览

仓库不附带构建时生成的截图。运行应用后，可以在本地查看实际界面；本地验收生成的截图只保留在 `test_data/snapshots/`。
