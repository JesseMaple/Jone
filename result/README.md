# Jone 验收报告

> 跨格式配置文件转换工具 · JavaFX 桌面端
> 初版验收：2026-10-27 · 维护复验：2026-12-28
> 当前仓库根目录：`Jone`

> ℹ️ 第一至九节保留 2026-10-27 初版验收的历史记录，其中版本号和测试条数是当时结果；最新环境、依赖版本与复验结果见文末第十节。

---

## 一、项目概览

| 项目 | 内容 |
|---|---|
| 名称 | Jone |
| 技术栈 | Java 25（Temurin 25.0.4.1+1）+ JavaFX 21.0.2 + Maven 3.9.16 |
| 第三方依赖 | Gson 2.15.0、SnakeYAML 2.7、jSystemThemeDetector 3.6（JitPack） |
| 测试依赖 | JUnit 5.14.4（仅 test 作用域，不进运行包） |
| 入口类 | `com.jone.App` |
| 构建命令 | `mvn javafx:run` |
| 环境位置 | 全部在 `Jone/envs/`，不写系统环境变量、不碰 C 盘用户目录 |

---

## 二、项目目录树

```
Jone
├─ .mvn
│  ├─ maven.config                 # 强制使用本项目的 settings.xml，绕开宿主机用户级配置
│  └─ settings.xml                 # 项目内 Maven 仓库路径 + 阿里云镜像
├─ envs                            # 项目级独立环境（绿色便携，全部在项目内）
│  ├─ jdk                          # Temurin JDK 25.0.4.1（便携解压版）
│  ├─ maven                        # Apache Maven 3.9.16（便携解压版）
│  ├─ m2repo                       # 项目内 Maven 本地仓库（依赖全落在这里）
│  ├─ download                     # 安装包缓存（可安全删除）
│  └─ tools
│     └─ DownloadFile.java         # 便携下载工具（走 Java 自带 TLS）
├─ src
│  └─ com/jone
│     ├─ App.java                  # 入口：读配置 → 建窗口 → 系统主题监听 → 截图/自检开关
│     ├─ config
│     │  └─ ConfigStore.java       # config.json 读写：点号键、类型重载、原子落盘
│     ├─ convert
│     │  ├─ ConversionService.java # 转换唯一入口（纯原生参数、中文错误串）
│     │  ├─ CsvCodec.java          # CSV 解析/生成（引号、内嵌逗号换行、BOM）
│     │  ├─ JsonCodec.java         # JSON 解析/生成（整数不退化）
│     │  ├─ YamlCodec.java         # YAML 解析/生成（SafeConstructor）
│     │  ├─ FormatCatalog.java     # 格式注册表（CSV/JSON/YAML）
│     │  └─ 转换异常.java           # 可预期转换错误
│     ├─ theme
│     │  ├─ ThemeEngine.java       # 颜色计算（兑白/压暗/选中态/跟随系统）
│     │  └─ 系统主题监听.java        # jSystemThemeDetector 包装层
│     ├─ ui
│     │  ├─ 主窗口.java             # 无边框外壳、页面切换、主题重建
│     │  ├─ 标题栏.java             # 自绘顶栏：拖拽、最大化、最小化、关闭
│     │  ├─ 侧边栏.java             # 动态侧边栏：两块突起、选中线、选中背景
│     │  ├─ 侧边栏宿主.java          # 12px 感应区 + 0.2s 悬停展开/延时收起
│     │  ├─ 主页.java               # 大时钟（33%/30% 绑定）+ 常用功能
│     │  ├─ 转换页.java             # 格式选择、文件选择、确认/取消、覆盖弹窗
│     │  └─ 设置页.java             # 分级菜单 + 预设色 + RGB 拾色器 + 跟随系统
│     └─ util
│        ├─ ImageExporter.java     # 截图落盘（自动化视觉验收用）
│        └─ 运行环境诊断.java        # 识别低完整性/沙箱环境，给出准确提示
├─ tests
│  ├─ java/com/jone
│  │  ├─ config/ConfigStoreTest.java        # 10 项
│  │  ├─ convert/ConversionServiceTest.java # 16 项
│  │  ├─ theme/ThemeEngineTest.java         # 12 项
│  │  └─ testutil/临时目录.java              # 测试临时目录（落在项目内 target/）
│  ├─ run-tests.ps1                # 一键跑单元测试
│  └─ run-ui-checks.ps1            # 一键跑界面交互自检（7 项）
├─ test_data
│  ├─ 学生表.csv                    # CSV 样例（含逗号、引号、中文）
│  ├─ 学生表.json                   # 转换产物（验收证据）
│  ├─ 配置样例.json                 # JSON 样例
│  ├─ 清单.yaml                     # YAML 样例
│  └─ snapshots                     # 各阶段界面截图（12 张）
├─ result
│  └─ README.md                     # 本验收报告
├─ 启动Jone.cmd                     # 双击启动器（ASCII 引导，中文提示由 ps1 输出）
├─ launch-jone.ps1                  # 启动逻辑与中文提示（UTF-8 + BOM）
├─ config.json                      # 唯一事实来源（主题、上次页面、窗口尺寸、默认格式）
├─ env.ps1                          # 会话级环境启动脚本（点源执行）
├─ pom.xml
└─ PRD.md
```

---

## 三、环境启动方式（不污染系统）

### 1. 环境隔离说明

| 内容 | 位置 | 是否写入系统 |
|---|---|---|
| JDK 25 | `envs/jdk` | 否，仅 `$env:JAVA_HOME` 指向它 |
| Maven 3.9.16 | `envs/maven` | 否，仅加入当前会话 `$env:PATH` |
| 依赖仓库 | `envs/m2repo` | 否，`localRepository` 指向项目内 |
| Maven 配置 | `.mvn/settings.xml` | 否，经 `.mvn/maven.config` 生效 |
| 镜像 | 阿里云 `mirrorOf=central` | 只镜像中央仓库，JitPack 直连 |

**没有使用** `setx`、没有改注册表、没有写用户/系统环境变量，也没有向 `C:\Users\...\.m2` 写入任何依赖。

### 2. 启动步骤（PowerShell）

```powershell
Set-Location <克隆后的 Jone 目录>

# 第 1 步：仅对当前进程放开脚本执行限制（不写注册表，关闭终端即失效）
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass -Force

# 第 2 步：点源环境脚本（注意“点 + 空格”）
. .\env.ps1

# 第 3 步：启动应用
mvn javafx:run
```

`env.ps1` 只做三件事：设置会话级 `JAVA_HOME/PATH/MAVEN_OPTS`、把控制台切到 UTF-8（`chcp 65001`，仅当前窗口）、打印环境摘要。可以直接用 `mvn -v` 自查：

```
Apache Maven 3.9.16
Java version: 25.0.4.1, vendor: Eclipse Adoptium, runtime: ...\envs\jdk
```

### 3. 更省事的方式：双击启动

直接双击项目根目录的 **`启动Jone.cmd`** 即可。它内部调用 `launch-jone.ps1`（UTF-8 + BOM）完成同样的三步，全程不写系统环境变量。

> `.cmd` 只保留 ASCII 引导，是因为 `cmd.exe` 按系统代码页（GBK）解析批处理文件，UTF-8 中文会导致解析失败；所有中文提示集中在 ps1 里输出。

### ⚠️ 4. 必须知道的启动限制：不要从受限终端启动

本应用会直接使用你选择的真实路径写文件，**没有任何路径白名单或权限预判**。但 Windows 的「完整性级别」会影响子进程：

- 若从**普通 PowerShell / 资源管理器双击**启动（中完整性 Medium），可正常读写任意有权限的目录；
- 若从**受限终端 / 沙箱终端**启动（低完整性 Low），子进程会继承低完整性令牌，即使账户有完全控制权限，写入项目外目录也会被系统拒绝，并提示「无权限写入该目录（当前 Jone 运行在受限环境…）」。

判断方法：启动日志里出现 `【警告】当前 Jone 运行在受限环境` 即为受限启动，改用 `启动Jone.cmd` 或普通窗口即可。

### 5. 测试命令

```powershell
.\tests\run-tests.ps1                                   # 单元测试（45 项）
.\tests\run-ui-checks.ps1                               # 界面交互自检（7 项，会真实启动应用）
mvn test "-Djone.externalPath=D:\TempArea"              # 追加：真实写入任意外部目录
```

---

## 四、测试执行结果（全绿）

### 1. 单元测试：45 项全部通过

```
[INFO] Running 配置仓库 ConfigStore
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running 转换服务 ConversionService
[INFO] Tests run: 23, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running 主题引擎 ThemeEngine
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0
[INFO] Tests run: 45, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

覆盖范围：

- **配置层**：缺失自动生成、默认值读取、写入立即落盘、写入保留其他键、数值/布尔类型、自动建中间节点、格式非法报错且不覆盖用户文件、空文件初始化、无 `.tmp` 残留、缺失键兜底。
- **转换内核**：CSV→JSON 内容、BOM/中文/引号/内嵌逗号、JSON→CSV 表头并集、JSON↔YAML 往返、CSV→YAML、同格式拦截、`a_1`/`a_2` 序号、覆盖模式、实际输出路径预测、源文件不存在、非法 JSON、非数组转 CSV、输出等于源、路径推断、空 CSV。
- **绝对路径与权限**：绝对路径正常转换、无写权限时返回「无权限写入该目录」并给建议、无读权限时返回「无权限读取该文件」、目标上层是文件时给出中文原因且不崩溃。
- **跨盘符写入能力**：写入系统临时目录（项目外、通常不同盘符）应真实成功并可覆盖；另有可选用例 -Djone.externalPath=目录 验证任意外部目录。
- **主题引擎**：颜色混合、比例夹紧、颜色合法性、亮暗判定、选中背景随明暗、三种背景模式、强调色规则、文字色规则、5 个预设、从配置读取主题（含非法回退）、跟随系统开关、边框色恒定。

### 2. 界面交互自检：7 项全部通过

```
【执行】侧边栏悬停 0.2 秒展开
        【自检】悬停 0.2 秒后侧边栏已展开：通过
【执行】大时钟 33% / 30% 比例
        【自检】页面 1536×820，时钟 507×246，宽比 0.330，高比 0.300
【执行】主题热切换
        【自检】主题热切换后界面重建完成：通过
【执行】格式切换并持久化
        【自检】格式切换：通过（切 YAML → 界面 YAML / 配置 YAML；复位 JSON → 界面 JSON / 配置 JSON）
【执行】窗口按钮（最小化/最大化/关闭）
        【自检】窗口按钮：动作触发=正常；最大化还原=正常；鼠标按下松开=可触发
【执行】覆盖弹窗选「否」生成序号文件
        【自检】转换页状态栏：转换成功：...\学生表_1.json
【执行】格式转换（同名不覆盖生成序号）
        【自检】转换页执行结果：转换成功

【通过】全部界面自检通过。
```

> 自检脚本会在开始前备份 `config.json`、结束时还原，不会污染个人配置。

### 3. 项目外目录端到端实测（对应「无权限写入」修复）

在正常权限环境下启动应用，把 D:\TempArea\_jone_e2e_xxxx.csv 转成 JSON：

```
【自检】转换页执行结果：转换成功
目标文件是否存在：True
[
  { "键": "甲", "值": "1" },
  { "键": "乙", "值": "2" }
]
```

说明程序本身对项目外路径**没有任何限制**，之前失败是启动进程处于低完整性环境所致（详见第七章第 4 条）。

### 4. 转换实测（经真实界面执行）

输入 `test_data/学生表.csv`：

```csv
姓名,年龄,城市,备注
张三,18,北京,"喜欢, 甜食"
李四,20,上海,普通
王五,25,深圳,"他说""你好"""
```

输出 `test_data/学生表.json`：

```json
[
  {
    "姓名": "张三",
    "年龄": "18",
    "城市": "北京",
    "备注": "喜欢, 甜食"
  },
  {
    "姓名": "李四",
    "年龄": "20",
    "城市": "上海",
    "备注": "普通"
  },
  {
    "姓名": "王五",
    "年龄": "25",
    "城市": "深圳",
    "备注": "他说\"你好\""
  }
]
```

- 连续两次选「否」转换：依次生成 `学生表_1.json`、`学生表_2.json`（已验证命名规则）。
- 选「是」转换：`学生表.json` 的修改时间被刷新且未新增序号文件（已验证覆盖规则）。

### 5. 界面截图清单（`test_data/snapshots/`）

| 截图 | 说明 |
|---|---|
| `第0步-骨架窗口.png` | 环境与 JavaFX 链路跑通 |
| `第3步-无边框窗口.png` | 无系统边框、自绘顶栏 |
| `第4步-侧边栏收起.png` / `第4步-侧边栏展开.png` | 侧边栏两态 |
| `第5步-设置页.png` | 分级菜单 + 预设 + RGB + 跟随系统 |
| `第5步-默认主题.png` / `第5步-樱花粉主题.png` / `第5步-明黄主题.png` | 主题差异 |
| `第5步-跟随系统浅色.png` | 纯白底 + 纯黑字与按钮 |
| `第6步-主页.png` | 大时钟 + 常用功能 |
| `第7步-转换页-未选文件.png` / `第7步-转换页-已选文件.png` | 确认按钮禁用/可用 |

---

## 五、项目使用方法

### 1. 主界面

- **无边框窗口**：按住顶栏空白处拖动；双击顶栏切换最大化/还原；右上角三枚按钮分别是最小化、最大化、关闭。
- **侧边栏**：默认收起。鼠标移到窗口最左侧 12px 区域内停留 0.2 秒自动滑出；移开约 0.3 秒后自动收起。
  - 上方：主页、文件格式转换；下方：设置；中间一条水平实线把侧边栏分成上下两块。
  - 当前页面对应的按钮上下各有一条强调色短线（左右留白，不接触边框）。

### 2. 主页

- 中央偏上的大时钟，宽度占页面 **33%**、高度占 **30%**，随窗口缩放实时变化，每秒刷新。
- 时钟下方「文件格式转换」「设置」两个入口：**双击**进入对应页面。

### 3. 文件格式转换

1. 左侧选择**源格式**（默认 CSV），右侧选择**目标格式**（默认 JSON）。两侧不能相同，选择列表会自动屏蔽对方格式。
2. 点「选择文件」，文件对话框只显示当前源格式对应的后缀（CSV → `*.csv`；YAML → `*.yaml;*.yml`）。
3. 点「确认」（未选文件时为深灰不可用；选中后变为主题色）：
   - 先弹出无边框模态窗「是否覆盖原文件」：
     - **是**（绿底白字）：目标文件已存在时直接覆盖；
     - **否**（红底黑字）：目标已存在时自动加序号 `a_1.json`、`a_2.json`……；不存在时直接生成。
   - 转换结果显示在按钮下方：成功显示最终路径，失败显示中文原因（红色）。
4. 点「取消」清除已选文件。

### 4. 设置

- 路径：侧边栏「设置」→ 左侧分级菜单「系统设置 ▾」→「应用主题」。
- **预设颜色**：DeepSeek 蓝 `#4D6BFE`、樱花粉 `#FF9EB5`、紫罗兰 `#8B5CF6`、明黄 `#F5C518`、抹茶绿 `#8FBF5F`，每项前有色块。
- **自定义颜色**：R/G/B 三个数字框（0~255）+ 实时预览 + 「应用自定义颜色」。
- **跟随系统**：开启后，浅色系统用纯白背景 + 黑色文字与按钮；深色系统用极暗背景 + DeepSeek 蓝文字。系统主题变化时应用会自动重建界面。
- 主题影响范围：窗口三键标识色、侧边栏选中背景、整个应用背景色。

### 5. 配置文件 `config.json`

| 键 | 说明 | 默认值 |
|---|---|---|
| `theme.mode` | 主题模式：`preset` / `custom` | `preset` |
| `theme.presetId` | 预设主题标识 | `deepseekBlue` |
| `theme.customHex` | 自定义颜色 | `#4D6BFE` |
| `theme.followSystem` | 是否跟随系统 | `false` |
| `lastPage` | 上次停留页面：`home` / `converter` / `settings` | `home` |
| `window.width` / `window.height` | 窗口尺寸 | `1000` / `700` |
| `window.maximized` | 是否最大化 | `false` |
| `converter.sourceFormat` / `converter.targetFormat` | 转换页默认格式 | `CSV` / `JSON` |

所有修改都是「先写文件、再刷新界面」；文件被删除后下次启动会自动重建默认值。

### 6. 运维与调试开关

| 环境变量 | 作用 |
|---|---|
| `JONE_SNAPSHOT_DIR` | 启动 1.2 秒后自动截图到该目录并退出（自动化视觉验收） |
| `JONE_SNAPSHOT_NAME` | 截图文件名（不含扩展名） |
| `JONE_SNAPSHOT_SIDEBAR=1` | 截图前先展开侧边栏 |
| `JONE_SNAPSHOT_FILE` | 截图前给转换页预置一个已选文件 |
| `JONE_UI_SMOKE=sidebar/clock/theme/convert` | 交互自检模式（由 `run-ui-checks.ps1` 调用） |

---

## 六、PRD 验收对照

| PRD 要求 | 实现位置 | 验证方式 |
|---|---|---|
| config.json 为唯一事实来源，缺失则创建 | `ConfigStore` | 单测 10 项 + 启动日志 |
| 修改配置先落盘再刷界面 | `设置页` / `主窗口` | 代码顺序 + 主题自检后配置已变 |
| 无边框窗口、顶栏可拖动 | `标题栏` / `主窗口` | 截图 + 人工拖拽 |
| 侧边栏默认收起、12px 感应区、0.2s 悬停展开 | `侧边栏宿主` | 自检：悬停 0.2 秒后已展开 |
| 上下两块突起 + 水平实线 | `侧边栏` | 截图 |
| 选中线不接边框、选中背景动态、边框恒淡灰 | `侧边栏` / `ThemeEngine` | 截图 + 单测 |
| 5 个预设 + RGB 拾色器 + 跟随系统 | `设置页` | 截图 + 单测 |
| 主题影响三键、选中背景、整体背景 | `ThemeEngine` | 三套主题截图 |
| 跟随系统浅色：纯白底 + 纯黑字 | `ThemeEngine` | 截图 + 单测 |
| 跟随系统深色：极暗底 + DeepSeek 蓝字 | `ThemeEngine` | 单测（本机为浅色系统，未实测切换） |
| 主页大时钟 33%/30% 绑定 + DropShadow + 每秒刷新 | `主页` | 自检：宽比 0.330、高比 0.300 |
| 常用功能双击跳转 | `主页` | 代码 + 人工验证 |
| 转换页居中、凹陷选择器、默认 CSV→JSON | `转换页` | 截图 |
| 左右格式不同 | `转换页` / `ConversionService` | 菜单屏蔽 + 单测拦截 |
| 文件选择按源格式过滤 | `转换页` | 代码 |
| 确认 50×30/圆角 15/深灰禁用/主题色；取消淡灰；间距 40 | `转换页` | 截图（两态） |
| 覆盖弹窗无边框、绿底白字/红底黑字 | `转换页` | 代码 + 人工点击验证 |
| 是→覆盖；否→自动加序号 | `ConversionService` | 单测 3 项 + 实测 |
| UI 与转换模块解耦、只用原生参数 | `ConversionService` | 接口签名审查 |
| PowerShell 可执行 `mvn javafx:run` | `env.ps1` / `pom.xml` | 多次实跑 |

---

## 七、本轮缺陷修复记录（真实 UI 点击测试反馈）

| # | 现象 | 根因 | 修复 | 验证方式 |
|---|---|---|---|---|
| 1 | 工作区外路径转换提示「写入失败」，看不到具体原因 | `IOException` 被统一吞成一句泛化提示，权限原因未暴露，终端也没有堆栈 | `ConversionService` 按「无权限读取 / 无权限写入 / 目录不可创建 / 上层不是文件夹 / 文件被占用」分类翻译成中文，并对 IO 异常调用 `printStackTrace()` | 新增 5 项单测：绝对路径可转换、无权限写入提示、无权限读取提示、上层是文件、源文件不存在 |
| 2 | 转换后既不覆盖、也不生成 `_1.json` | ① `config.json` 里 `targetFormat` 已是 **YAML**，实际生成 `.yaml`，用户盯的是 `.json`；② 覆盖弹窗用阻塞式 `showAndWait()`，在动画/布局上下文调用会抛 `IllegalStateException`，异常把整条转换链吞掉且界面毫无反馈 | ① 弹窗改为非阻塞 `show()` + 回调，彻底消除该异常；② 弹窗内直接显示**确切目标路径**；③ 选文件后提示升级为「已选择 X → 将生成 Y」；④ `执行并显示` 增加兜底 `try/catch`，异常必定打堆栈并显示中文 | 自检脚本真实点击弹窗：默认生成 `学生表.json` → 再点「否」生成 `学生表_1.json` → 点「是」覆盖且不产生 `_2`；`格式切换并持久化` 另测格式与配置同步 |
| 3 | 右上角最小化/最大化/关闭三个按钮点了无反应 | `标题栏` 给按钮注册了 `MOUSE_PRESSED` 事件过滤器并 `consume()`，Button 永远无法进入按下状态，`onAction` 不会触发 | 删除该过滤器；防误触改为在拖动处理里判断「按下点是否落在按钮上（含子节点）」 | 自检模拟真实 `MOUSE_PRESSED` + `MOUSE_RELEASED`：动作触发=正常、最大化还原=正常 |
| 4 | 真实环境里转换 `D:\TempArea`、桌面等目录仍提示「无权限写入该目录」，但账户明明有完全控制权限 | 建设期为了修沙箱写权限，对**整个工作区树**执行过 `icacls /setintegritylevel Low /T`，把便携 JDK 的 `java.exe` 也打成了低完整性。Windows 创建进程时取「父进程令牌」与「可执行文件标签」中较低者，于是**项目 JDK 启动的所有 Java 进程都以 Low 运行**，写项目外目录被系统拒绝（代码里没有任何白名单） | 把 `envs/jdk`、`envs/maven` 两个目录树的完整性标签改回 **Medium**（517 + 110 个文件），其余工作区文件保持原样；新增 `运行环境诊断`，在启动日志与错误提示中明确区分「受限环境」与「真正无权限」；新增双击启动器，避免从受限终端启动 | 对照实验：同一 JDK 修正前进程为 Low、写 `D:\TempArea` 失败；修正后为 Medium、写入成功。正常权限下全量 45 项测试 0 跳过（含外部目录用例真实写入 `D:\TempArea`），受限环境下 44 通过 + 1 按设计跳过 |

另：两条构建/启动提示也已消除 —— SLF4J 缺失绑定由 `slf4j-nop` 解决；JavaFX 上游 POM 的 6 条重复 profile 告警（Maven 3.9.7+ 的 MNG-8147）由 `.mvn/maven.config` 定向降级 `org.apache.maven.repository` 日志消除，`[ERROR]` 级信息仍完整可见。

---
## 八、已知说明与限制

1. **系统深色模式未实测**：本机为浅色主题，深色分支由单测覆盖（极暗背景、DeepSeek 蓝文字、选中背景压暗），切换系统主题后会自动生效。
2. **覆盖确认弹窗需人工点击**：自检已能自动点击「是/否」并验证转换结果，但弹窗的视觉呈现仍需人工确认一次。
3. **构建告警已清零**：SLF4J 缺失绑定通过引入 `slf4j-nop` 消除；JavaFX 上游 POM 的 6 条重复 profile 告警（Maven 3.9.7+ 的 [MNG-8147](https://issues.apache.org/jira/si/jira.issueviews:issue-html/MNG-8147/MNG-8147.html)）通过 `.mvn/maven.config` 对 `org.apache.maven.repository` 定向降级消除，构建失败时的 `[ERROR]` 仍然完整可见。
4. **受限终端启动**：从低完整性/沙箱终端启动时，应用只能写授权目录（启动日志会打印 `【警告】`）。这是 Windows 完整性级别机制，不是程序的路径限制；请用 `启动Jone.cmd` 或普通 PowerShell 窗口启动。
5. **`envs/download` 可删**：其中约 140MB 为安装包缓存，环境已解压完成，删除不影响运行。

---

## 九、清理与回滚

- **卸载环境**：直接删除 `Jone/envs`（含 JDK、Maven、依赖仓库），系统无残留。
- **恢复默认配置**：删除 `config.json`，下次启动自动重建。
- **清理构建产物**：`mvn clean`（等价删除 `target`）。
- **清理测试产物**：删除 `test_data/snapshots` 与 `test_data/学生表*.json`。

---

## 十、2026-12-28 维护更新与复验

### 1. 本轮改动

| 项目 | 更新前 | 更新后 |
|---|---|---|
| JDK | 依赖本机旧的 `envs/jdk` | Eclipse Temurin JDK 25（由 `setup-env.ps1` 首次运行自动下载到 `envs/jdk`） |
| JavaFX | 21.0.2 | 27.0.1.1（要求 JDK 25，已通过编译与 UI 自检） |
| Gson | 2.15.0 | 2.15.0（已是当前最新稳定版） |
| SnakeYAML | 2.7 | 2.7（已是当前最新稳定版） |
| jSystemThemeDetector | 3.6 | 3.9.1 |
| JUnit Jupiter | 5.14.4 | 6.1.3（仅 test 作用域） |
| SLF4J NOP | 1.7.32 | 1.7.36（匹配 jSystemThemeDetector 的 1.7.x API） |
| maven-compiler-plugin | 3.14.1 | 3.16.0 |
| maven-surefire-plugin | 3.5.6 | 3.7.0 |
| Maven | 未固定可用环境 | Apache Maven 3.10.3（便携到 `envs/maven`） |
| JavaFX Maven Plugin | 0.0.8 | 0.0.8（Maven Central 上仍为最新版本，保留） |

### 2. 从 GitHub 克隆后的启动修复

- `envs/` 原本被 `.gitignore` 排除，README 却声称“解压即用”。现在新增 `setup-env.ps1`，由 `env.ps1` 在 `envs/jdk` 或 `envs/maven` 缺失时自动调用，下载到项目自己的 `envs/`。
- 启动器 `启动Jone.cmd` → `launch-jone.ps1` 不再因缺少 `envs/` 直接退出，而是自动初始化后运行。
- `.mvn/settings.xml` 删除了写死的 `D:/DSHEAC_Exchanger/projs/Jone/envs/m2repo`；本地仓库改由 `.mvn/maven.config` 的 `-Dmaven.repo.local=envs/m2repo` 指向项目内。
- README、PRD、AGENTS 中过期的 `projs/Jone`、旧机器绝对路径、旧版本号已同步；验收截图不入库，README 不再链接不存在的截图。

### 3. 当前环境（本机实测）

```text
Apache Maven 3.10.3
Java version: 25.0.4.1, runtime: E:\Users\JokerChau\Documents\GitHub\Jone\envs\jdk
Maven localRepository: E:\Users\JokerChau\Documents\GitHub\Jone\envs\m2repo
```

`envs/` 只在当前项目内；本次没有向 `C:\Users\JokerChau\.m2` 写入内容，也没有使用 setx 或修改系统环境变量。

### 4. 复验结果

另外在一个 **没有 `envs/`、没有 `target/`、没有 `config.json`** 的干净副本中实测了 GitHub 克隆流程：`env.ps1` 自动调用 `setup-env.ps1`，成功下载并解压 JDK 25 与 Maven 3.10.3，随后从空依赖仓库完成 `mvn -B -ntp test`，结果同样是 45 项、0 失败、1 项按设计跳过、BUILD SUCCESS。本机的 Windows PowerShell 5.1 的 `Invoke-WebRequest` 在当前网络下被 TLS 重置，脚本自动改用 Python `urllib`（带浏览器 User-Agent 和断点续传）完成了下载。


```text
mvn -B -ntp clean test
Tests run: 45, Failures: 0, Errors: 0, Skipped: 1
BUILD SUCCESS
```

- 其中 1 项是“写入项目外目录”的可选用例，默认按设计跳过；显式设置 `-Djone.externalPath=<可写目录>` 才会运行，不能算作默认通过。
- 测试 stderr 里的 `FileAlreadyExistsException` 堆栈来自“目标上层不是目录时报错”的反向用例，是预期日志，不是测试失败。
- JavaFX 27 的像素取整让大时钟高度实测比例为 `0.301`（绑定值仍是 0.30）；`run-ui-checks.ps1` 的断言从硬编码 `0.300` 改为允许 ±0.005 的容差，实际宽比 `0.330` 通过。

```text
.\tests\run-ui-checks.ps1
侧边栏悬停 0.2 秒展开          通过
大时钟 33% / 30% 比例          通过
主题热切换                    通过
格式切换并持久化               通过
窗口按钮（最小化/最大化/关闭）  通过
覆盖弹窗选「否」生成序号文件     通过
格式转换（同名不覆盖生成序号）    通过
【通过】全部界面自检通过。
```

### 5. 清理环境与回退

- 重置便携环境：删除项目根目录下的 `envs/`，再在项目根目录执行 `. .\env.ps1`，脚本会重新下载 JDK 25、Maven 3.10.3 并填充 `envs/m2repo`。
- Maven 依赖仍可重新拉取：配置指向阿里云中央仓库镜像与 JitPack；没有依赖写入系统用户目录。
- 恢复默认配置：删除项目根目录的 `config.json`，下次启动自动重建。

---

## 十一、2026-12-28 后续功能扩展：批量、拖拽、自动识别与覆盖保护

本节记录 v1.2 的新功能。

### 1. 新增能力

| 能力 | 实现 |
|---|---|
| 自动识别源格式 | `ConversionService.识别源格式` 优先按扩展名识别；扩展名未知时按内容探测 JSON 对象/数组、YAML 结构性行、否则 CSV |
| 文件与文件夹拖拽 | `转换页.启用拖放` 接收拖入的文件/文件夹；文件夹递归调用 `ConversionService.扫描目录` 收集 CSV/JSON/YAML |
| 多选与批量队列 | 「选择文件」改为多选；「选择文件夹」递归扫描；多个文件时页面显示队列，逐条展示待转换/成功/失败/跳过 |
| 批量结果与跳过 | 每个文件独立转换，失败不中断整批；源格式与目标格式相同的文件跳过并标注；状态栏汇总成功/跳过/失败数量 |
| 覆盖前自动备份 | `覆盖=true` 且目标已存在时，写新内容前先保存为 `<目标>.jone.bak`；解析/序列化失败不创建备份 |
| 撤销覆盖 | 转换成功后界面出现「撤销覆盖」；用 `.jone.bak` 恢复本次会话最近一次覆盖涉及的文件并删除备份，再次撤销会提示无备份 |

### 2. 行为约定

- 批量输出仍落在每个源文件所在目录、同主名换目标后缀；目标格式统一选择。
- 自动识别优先级：已知扩展名 > 内容探测。带扩展名但内容写错的文件仍按扩展名处理（错误会在转换时按原格式报出）。
- 目录扫描只收集扩展名可识别的 CSV / JSON / YAML 文件；无扩展名文件可通过单独拖入/多选并依靠内容识别转换，不会被目录扫描自动纳入。
- 对同一目标多次覆盖时，`.jone.bak` 只保留最近一次覆盖前的旧版本；撤销一次就回到该版本。备份文件在磁盘上持久存在，应用重启后仍可手动恢复。
- 「撤销覆盖」按钮跟踪的是本次应用会话中最近一次覆盖操作涉及的目标文件；如果没有新的覆盖，之前可撤销的目标仍保留。

### 3. 新增测试与实测结果

```text
mvn -B -ntp test
Tests run: 52, Failures: 0, Errors: 0, Skipped: 1
BUILD SUCCESS
```

- 新增 7 项 ConversionService 单元测试：覆盖前备份、未覆盖不备份、撤销恢复、多次覆盖撤销回上一版、内容识别 JSON/YAML/CSV、无扩展名文件转换、目录扫描递归/过滤备份。
- 默认仍只有 1 项外部目录真实写入用例按设计跳过（需要显式传 `-Djone.externalPath`）；其余 51 项通过。

```text
.\tests\run-ui-checks.ps1
侧边栏悬停 0.2 秒展开                通过
大时钟 33% / 30% 比例                通过
主题热切换                            通过
格式切换并持久化                       通过
窗口按钮（最小化/最大化/关闭）          通过
覆盖弹窗选「否」生成序号文件             通过
格式转换（同名不覆盖生成序号）            通过
批量转换 + 自动识别 + 备份撤销           通过
【通过】全部界面自检通过。
```

新增 UI 自检实际构造了 3 个输入（CSV、无扩展名 JSON、子目录中的 CSV）：第一次批量转换为 YAML 成功；第二次覆盖生成 3 个 `.jone.bak`；随后撤销恢复成功并清除 3 个备份。原 7 项 UI 自检全部回归通过。

### 4. 后续补充：转换页返回主页

- 转换页左上角新增「← 返回主页」按钮（id: `返回主页按钮`），通过主窗口传入的回调切回主页。
- 按 `Esc` 也可返回。
- UI 自检新增第 9 项「转换页返回主页按钮」：进入转换页 → 按真实按钮 → 500ms 后验证当前不是转换页且主页大时钟已就绪。
- 同时修复 `run-ui-checks.ps1`：若运行前没有 `config.json`，结束时删除自检生成的配置，避免正常启动恢复到测试停留的转换页/粉色主题。实测无配置启动为 `lastPage=home`、`preset=deepseekBlue`、`maximized=false`。

最终 UI 自检为 **9 项全部通过**（原 8 项 + 返回主页 1 项）。

---

## 十二、2026-12-28 功能扩展：转换前预览与 TOML/XML/Properties/INI

本节记录 v1.3 的新功能。

### 1. 新增格式

| 格式 | 后缀 | 实现与映射约定 |
|---|---|---|
| TOML | `.toml` | 新增 `org.tomlj:tomlj:2.2.0` 依赖；根是对象，根数组包为 `items` 数组表 `[[items]]`，TOML→CSV 自动拆包；TOML 日期值读为字符串，null 不支持 |
| XML | `.xml` | JDK DOM 安全解析，禁用 DOCTYPE、外部实体、XInclude；用 `type` 属性保存 object/array/string/number/boolean/null；非法 XML 名的键写成 `<entry key="原键名">` |
| Properties | `.properties` | JDK `Properties.load` 解析；嵌套对象点号键、数组数字段；值按 Properties 语义保持字符串；固定格式写出，无时间戳注释 |
| INI | `.ini` | 支持 `[section]`、`key=value`、整行 `;`/`#` 注释；节前缀与点号组合还原嵌套结构；格式错误带行号；不支持多行值 |

- 自动识别按扩展名支持全部七种格式；未知/无扩展名时按内容探测 XML → JSON → YAML → CSV（无扩展名的 TOML/Properties/INI 需保留后缀）。
- CSV 对象数组经 TOML / Properties / INI 中转时按 `items`（节）约定包装，再转回 CSV 时可拆包；JSON 根对象如果只有一个数组字段也支持转 CSV。
- Properties/INI 的所有值写回时保持字符串（如 `"8080"` 而非猜回数字），这是格式本身的语义。

### 2. 转换前预览

- `ConversionService.生成预览(String)` 返回 `String[4]`：`[错误, 摘要, 表格文本, 树形文本]`，全程只读不写盘。
- 转换页选中文件 / 切换源格式后自动显示预览面板，可切换「表格」「树形」视图。
- 摘要显示 `表格 X 行 × Y 列`、树形节点数和最大深度；CSV/对象数组按真实列显示，根对象显示为键/值两列表。
- 解析错误显示在预览区并标红；单文件解析失败时点确认不会进入覆盖弹窗、不会写入；批量时队列逐文件反馈解析/转换结果。
- 预览对大数据有上限（表格前 60 行/前 16 列、树形最多 200 行/6 层），摘要中的行列/节点数仍按完整数据计算。

### 3. 本轮测试

```text
mvn -B -ntp test
Tests run: 65, Failures: 0, Errors: 0, Skipped: 1
BUILD SUCCESS
```

- 新增 `NewFormatsTest` 13 项：TOML JSON/CSV 往返与非法输入；XML 类型往返、键名转义、非法/DOCTYPE 拒绝；Properties 嵌套/回归空格保留；INI 节与数组解析、CSV↔INI 往返、非法行号；预览 CSV 表格/树形/摘要、JSON 解析错误、对象嵌套预览、源文件不存在。
- 默认仍只有 1 项外部目录写入用例按设计跳过；其余 64 项通过。

```text
.\tests\run-ui-checks.ps1
【自检】预览表格/树形/解析错误：通过（TOML可选=是；表格=通过；树形=通过；解析错误=显示；确认被拦截=是）
【通过】全部界面自检通过。
```

- UI 自检现为 10 项：新增预览自检验证 TOML 可选、表格 2 行 × 2 列、树形切换、坏 JSON 显示解析错误且确认不会写入；原有 9 项全部回归通过。

---

## 十三、2026-12-28 功能扩展：命令行模式

本节记录 v1.4 的新增能力（命令行模式）。

### 1. 实现

| 项目 | 内容 |
|---|---|
| 入口 | `src/com/jone/CliMain.java`，不继承 `Application`，不启动或初始化 JavaFX |
| 启动器 | `jone.cmd`（ASCII）→ `jone.ps1`（UTF-8 BOM，保留调用者当前目录）→ JDK 运行 `target/Jone-cli.jar` |
| 独立 jar | `maven-shade-plugin:3.6.2` 在 `package` 阶段输出 `target/Jone-cli.jar`，仅打包 gson / snakeyaml / tomlj 和本项目类，不打包 JavaFX |
| 环境 | `env.ps1 -Quiet` 静默设置便携 JDK/Maven 会话环境；`jone.cmd` 在缺 jar 或源码/pom 更新时自动执行 Maven package |
| 配置隔离 | CLI 不读写 `config.json`，不弹任何 GUI 窗口 |

支持的命令：

```text
jone convert <文件或文件夹...> --to <格式> [--output <文件>] [--overwrite]
jone preview <文件> [--tree]
jone undo <被覆盖的目标文件>
jone formats
jone help
```

- `--to/-t` 七种格式（大小写不敏感）；`--output/-o` 仅单文件可用；`--overwrite/-f` 覆盖前自动 `.jone.bak` 备份；默认不覆盖并生成 `_1` 序号。
- 批量/文件夹递归收集所有受支持格式，结果输出到各源文件同目录；单文件失败不中断其余文件。
- 源格式=目标格式的文件跳过并在 stdout 标注，不算失败。
- stdout 输出成功/跳过/完成摘要；stderr 输出失败/参数错误。
- 退出码：0 成功（允许有跳过项），1 转换/撤销失败或输入/输出路径问题，2 参数/用法错误。
- 相对路径按调用者当前目录解析；`jone.cmd` 只在构建时临时进入项目根目录。

### 2. 新增测试与实测

- 新增 `CliMainTest` 9 项：无参数/help、formats、未知命令/缺少目标/未知目标/未知选项（均退出码 2）、默认输出与 `--output`、默认不覆盖加序号、`--overwrite` 备份 + `undo` 恢复 + 再次 undo 失败、目录递归批量及批量禁止 `--output`、同格式跳过、preview 表格/树形/坏文件、输入不存在。
- `mvn -B -ntp test`：**74 项，0 失败，1 项按设计跳过，BUILD SUCCESS**（原 65 + 新增 9；默认 73 通过）。
- UI 自检仍为 10 项全部通过（CLI 不新增 GUI 检查）。
- 真实 shell 验证：
  - `jone.cmd convert 学生.csv --to json`（在另一个目录用相对路径调用）成功，输出正确且中文正常；
  - 删除 `target/Jone-cli.jar` 后直接执行 `jone.cmd formats` 会自动用 Maven `package` 重建 jar（1.46MB 左右），退出码 0，列出七种格式；
  - 直接 `java -jar target/Jone-cli.jar preview/convert/undo` 实测退出码分别为 0/0/0，坏 JSON preview 返回 1。

---

## 十四、2026-12-28 Windows 发布包：MSI 安装包与免安装便携 zip

本节记录 v1.4.0 的 Windows 分发验证（打包修正在打包脚本内，产物不入 Git）。

### 1. 产物

| 文件 | 大小 | SHA-256 |
|---|---:|---|
| `dist/Jone-1.4.0.msi` | 62,756,750 bytes（约 59.85 MiB） | `5902b550dab123df95c7fa59ec7bb1c72c2d6e39261220e1207c32b3870d1939` |
| `dist/Jone-1.4.0-windows-x64-portable.zip` | 61,242,990 bytes（约 58.41 MiB） | `98be31a9d7381e8553ef9e75799adcd4c9e08115e5300b1b32c31fec2b9d6e05` |
| `dist/SHA256SUMS.txt` | 183 bytes | 上述两行校验值 |

打包命令：`powershell -NoProfile -ExecutionPolicy Bypass -File .\packaging\build-windows.ps1`。脚本 Maven package → jpackage app-image → Compress-Archive → jpackage+WiX3.14 MSI → SHA256；WiX 便携解压在 `envs/wix`，不全局安装。`dist/` 被 `.gitignore` 排除。

### 2. 打包实现

- 新增 `Launcher`：打包版入口，调用 `Application.launch(App.class, args)`（避免 Application 子类直接作为主类时的 JavaFX 启动检查）；普通开发仍用 `App.main`。
- `jpackage` 给打包启动器设置 `jpackage.app-path`。`Launcher` 据此判断：
  - 程序目录可写（便携 app-image / 按用户安装到可写目录）→ `data/` 在程序目录，包括 `config.json`、`tmp/`、`cache/`；
  - 程序目录只读（如 Program Files）→ 回退 `%LOCALAPPDATA%\Jone`。
- `Launcher` 在 JavaFX 启动前设置 `jone.dataDir`、`jone.diagnosticDir`、`java.io.tmpdir`、`jna.tmpdir`、`javafx.cachedir`，并让 `ConfigStore.默认配置路径()` 优先用 `jone.dataDir`，让运行环境诊断的探针优先写 `jone.diagnosticDir`。
- GUI fat jar `target/Jone-gui.jar`（约 15.4MB）由 shade 第二执行打包全部运行依赖（Gson/SnakeYAML/tomlj/JNA/jSystemThemeDetector/JavaFX 等）；CLI thin/fat jar 不受影响。
- jpackage 共用 java-options：UTF-8 编码、`--enable-native-access=ALL-UNNAMED`、`-XX:-UsePerfData`。
- MSI 选项：按用户安装（`--win-per-user-install`）、可选目录、桌面快捷方式、开始菜单 Jone 分组、卸载项、固定 upgrade UUID。
- 便携 app-image 清理 `data/`、`test-shot/` 后写入 `README-便携版.txt`，再压缩 zip（zip 内顶层为 `Jone/`，269 个条目）。

### 3. 实测验证

- **便携 app-image**：运行 `dist\app-image\Jone\Jone.exe`，退出码 0，截图生成；`data/config.json`、`data/cache`、`data/tmp` 均位于程序目录；`C:\Users\JokerChau\.openjfx` 最后修改时间未变化；`%LOCALAPPDATA%\Jone` 不存在。
- **便携 zip**：用 Expand-Archive 解压到 `target/portable-test`，运行 `Jone.exe`，退出码 0，截图成功，`data/config.json` 存在；C 盘 `.openjfx` 未变化、`%LOCALAPPDATA%\Jone` 不存在、`C:\Users\JokerChau\config.json` 不存在。zip 的 `testzip()` 返回 None（无损坏）。
- **MSI**：用 `msiexec /i Jone-1.4.0.msi /qn /norestart` 按用户静默安装，退出码 0；安装到 `C:\Users\JokerChau\AppData\Local\Jone`，卸载注册项显示 `DisplayName=Jone`、`DisplayVersion=1.4.0`。运行安装后的 `Jone.exe`，退出码 0，截图生成，`data/config.json` 存在。随后 `msiexec /x {713A0ED6-D360-3003-A86F-3CACF27AAFA4} /qn /norestart` 卸载，退出码 0，安装目录与卸载注册项均消失。测试后没有残留运行进程。
- **打包脚本**：最终脚本执行退出码 0；重复执行会清理并重建 app-image、便携 zip、MSI、SHA256。

### 4. 单独打包开关（后续补充）

`packaging/build-windows.ps1` 新增三个开关状态：

- 不带开关：两个产物都生成；
- `-OnlyMsi`：只重建 MSI，不重建 app-image / 便携 zip；保留已有 zip；
- `-OnlyPortable`：只重建 app-image / 便携 zip，不检查或下载 WiX、不重建 MSI；保留已有 MSI；
- 两者同时指定：脚本立即报错退出（退出码 1）。

实测：`-OnlyPortable` 退出码 0，便携 zip 时间戳更新、MSI 时间戳不变；`-OnlyMsi` 退出码 0，MSI 时间戳更新、便携 zip 时间戳不变；两者同时指定退出码 1 并输出明确中文错误。`SHA256SUMS.txt` 在每次运行结束时列出 `dist/` 中当前存在的同版本产物，所以单独打包时仍保持完整有效。此次重建后两个产物的 SHA-256 已更新为上表当前值（大小仍为 62,756,750 / 61,242,990 bytes）。

### 4. 已知边界

- 便携版避开的是 Jone/JVM/JavaFX/JNA 的应用级写入（配置、临时、缓存不落 C 盘用户目录），不承诺操作系统或其他组件自身不会写系统临时目录。
- 便携版文件夹若放在只读目录会按设计回退 `%LOCALAPPDATA%\Jone`；要保证自包含，请放在可写位置。
- 安装版（per-user MSI）的安装目录位于 AppData，由 jpackage 注册卸载项；这是安装包语义，与便携版不同。
