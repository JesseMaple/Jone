package com.jone.convert;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * 转换服务：应用唯一的格式转换入口，界面层只与它打交道。
 *
 * 接口约束（PRD 第四章）：
 * - 所有对外方法只接收 String / boolean 等原生类型，不传任何自定义实体；
 * - 所有异常都在内部消化，只向调用方返回空字符串（成功）或中文错误信息（失败）。
 *
 * 转换语义：
 * - CSV ↔ JSON ↔ YAML 任意两两互转，同格式直接拦截；
 * - CSV 以表头作为对象字段名，值为字符串；JSON/YAML 转 CSV 时表头取所有行键的并集；
 * - 覆盖参数为 false 且目标已存在时，自动在文件名后追加 _1、_2 递增序号。
 *
 * - 覆盖已有目标前自动备份为 .jone.bak，可调用 撤销覆盖() 恢复；
 * - 支持根据扩展名/内容识别源格式，并递归扫描目录供批量转换使用。
 */
public final class ConversionService {

    /** 覆盖前自动备份的后缀：原目标文件会保存为「目标路径 + .jone.bak」。 */
    public static final String 备份后缀 = ".jone.bak";

    private static final Gson 紧凑输出器 = new GsonBuilder()
            .serializeNulls()
            .disableHtmlEscaping()
            .create();

    private ConversionService() {
        throw new UnsupportedOperationException("工具类禁止实例化");
    }

    // ------------------------------------------------------------------
    // 校验类接口
    // ------------------------------------------------------------------

    /**
     * 校验一对源/目标格式是否允许转换。
     *
     * @return 空字符串表示允许；否则是中文原因
     */
    public static String 校验(String 源格式, String 目标格式) {
        String 源 = FormatCatalog.标准格式名(源格式);
        String 目标 = FormatCatalog.标准格式名(目标格式);
        if (源.isEmpty()) {
            return "不支持源格式：" + (源格式 == null ? "空" : 源格式);
        }
        if (目标.isEmpty()) {
            return "不支持目标格式：" + (目标格式 == null ? "空" : 目标格式);
        }
        if (源.equals(目标)) {
            return "源格式与目标格式不能相同（" + 源 + "）。";
        }
        return "";
    }

    /**
     * 判断一对格式是否允许转换。
     */
    public static boolean 可转换(String 源格式, String 目标格式) {
        return 校验(源格式, 目标格式).isEmpty();
    }

    /**
     * 自动识别源文件格式：优先看扩展名；扩展名不可识别时按内容探测。
     *
     * 内容探测顺序：JSON 对象/数组 → YAML 缩进结构或「键: 值」行 → CSV。
     * 这样拖入无扩展名或 .txt 的配置文件时也能工作。
     *
     * @return 标准格式名（CSV / JSON / YAML）；无法读取时返回空字符串
     */
    public static String 识别源格式(String 输入路径) {
        String 按后缀 = FormatCatalog.根据文件名推断格式(输入路径);
        if (!按后缀.isEmpty()) {
            return 按后缀;
        }
        if (输入路径 == null || 输入路径.isBlank()) {
            return "";
        }
        try {
            Path 文件 = Path.of(输入路径);
            if (!Files.isRegularFile(文件)) {
                return "";
            }
            String 文本 = 读取文本(文件);
            String 去空白 = 文本.stripLeading();
            if (去空白.isEmpty()) {
                return FormatCatalog.CSV;
            }
            if (去空白.startsWith("<")) {
                return FormatCatalog.XML;
            }
            if (去空白.startsWith("{") || 去空白.startsWith("[")) {
                return FormatCatalog.JSON;
            }
            for (String 行 : 文本.split("\\R")) {
                String 去行空白 = 行.stripLeading();
                if (去行空白.isEmpty() || 去行空白.startsWith("#")) {
                    continue;
                }
                if (去行空白.startsWith("---") || 去行空白.startsWith("- ")) {
                    return FormatCatalog.YAML;
                }
                if (去行空白.indexOf(':') > 0) {
                    return FormatCatalog.YAML;
                }
                break;
            }
            return FormatCatalog.CSV;
        } catch (IOException | InvalidPathException 异常) {
            return "";
        }
    }

    /**
     * 返回某个目标文件对应的备份路径（不检查文件是否真的存在）。
     */
    public static String 备份路径(String 目标路径) {
        if (目标路径 == null || 目标路径.isBlank()) {
            return "";
        }
        return 目标路径 + 备份后缀;
    }

    /**
     * 判断目标文件当前是否存在可撤销的覆盖前备份。
     */
    public static boolean 存在备份(String 目标路径) {
        String 备份 = 备份路径(目标路径);
        if (备份.isEmpty()) {
            return false;
        }
        try {
            return Files.isRegularFile(Path.of(备份));
        } catch (InvalidPathException 异常) {
            return false;
        }
    }

    /**
     * 撤销一次覆盖：用 .jone.bak 恢复目标文件，成功后删除备份。
     *
     * @return 空字符串表示恢复成功；否则是中文错误信息
     */
    public static String 撤销覆盖(String 目标路径) {
        if (目标路径 == null || 目标路径.isBlank()) {
            return "目标路径为空，无法撤销覆盖。";
        }
        try {
            Path 目标 = Path.of(目标路径);
            Path 备份 = Path.of(备份路径(目标路径));
            if (!Files.isRegularFile(备份)) {
                return "没有可撤销的备份：" + 备份;
            }
            try {
                Files.copy(备份, 目标, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException 异常) {
                异常.printStackTrace();
                return "撤销覆盖失败：" + 目标 + "（" + 异常.getMessage() + "）";
            }
            try {
                Files.deleteIfExists(备份);
            } catch (IOException 异常) {
                异常.printStackTrace();
                return "原文件已恢复，但清理备份失败：" + 备份 + "（" + 异常.getMessage() + "）";
            }
            return "";
        } catch (InvalidPathException 异常) {
            return "目标路径非法：" + 异常.getInput();
        }
    }

    /**
     * 递归扫描目录内带已知扩展名的文件，用于批量/目录转换队列。
     *
     * 只按扩展名收集（CSV / JSON / YAML / YML），不读取内容；目录不存在或读取失败时返回空数组。
     */
    public static String[] 扫描目录(String 目录路径) {
        if (目录路径 == null || 目录路径.isBlank()) {
            return new String[0];
        }
        try {
            Path 根 = Path.of(目录路径);
            if (!Files.isDirectory(根)) {
                return new String[0];
            }
            try (Stream<Path> 路径流 = Files.walk(根)) {
                return 路径流
                        .filter(Files::isRegularFile)
                        .filter(路径 -> !FormatCatalog.根据文件名推断格式(
                                路径.getFileName() == null ? "" : 路径.getFileName().toString()).isEmpty())
                        .map(路径 -> 路径.toAbsolutePath().normalize().toString())
                        .sorted()
                        .toArray(String[]::new);
            }
        } catch (IOException | InvalidPathException | UncheckedIOException 异常) {
            return new String[0];
        }
    }

    // ------------------------------------------------------------------
    // 路径计算接口
    // ------------------------------------------------------------------

    /**
     * 根据源文件路径与目标格式，推测默认输出路径（与源文件同目录、同主文件名、换后缀）。
     *
     * @return 输出路径；无法推断时返回空字符串
     */
    public static String 推测输出路径(String 输入路径, String 目标格式) {
        String 后缀 = FormatCatalog.后缀(目标格式);
        if (输入路径 == null || 输入路径.isBlank() || 后缀.isEmpty()) {
            return "";
        }
        try {
            Path 源 = Path.of(输入路径);
            String 文件名 = 源.getFileName() == null ? "" : 源.getFileName().toString();
            int 点位置 = 文件名.lastIndexOf('.');
            String 主名 = 点位置 > 0 ? 文件名.substring(0, 点位置) : 文件名;
            String 新文件名 = 主名 + "." + 后缀;
            Path 目录 = 源.getParent();
            Path 结果 = 目录 == null ? Path.of(新文件名) : 目录.resolve(新文件名);
            return 结果.toString();
        } catch (InvalidPathException 异常) {
            return "";
        }
    }

    /**
     * 按「是否覆盖」规则解决同名冲突。
     * 覆盖为 true 或目标不存在时原样返回；否则追加 _1、_2……直到不冲突。
     */
    public static String 解决命名冲突(String 期望输出路径, boolean 覆盖) {
        if (期望输出路径 == null || 期望输出路径.isBlank()) {
            return "";
        }
        try {
            Path 期望 = Path.of(期望输出路径);
            if (覆盖 || !Files.exists(期望)) {
                return 期望.toString();
            }
            String 文件名 = 期望.getFileName() == null ? "" : 期望.getFileName().toString();
            int 点位置 = 文件名.lastIndexOf('.');
            String 主名 = 点位置 > 0 ? 文件名.substring(0, 点位置) : 文件名;
            String 扩展名 = 点位置 > 0 ? 文件名.substring(点位置) : "";
            Path 目录 = 期望.getParent();
            for (int 序号 = 1; 序号 <= 9999; 序号++) {
                String 候选名 = 主名 + "_" + 序号 + 扩展名;
                Path 候选 = 目录 == null ? Path.of(候选名) : 目录.resolve(候选名);
                if (!Files.exists(候选)) {
                    return 候选.toString();
                }
            }
            return 期望.toString();
        } catch (InvalidPathException 异常) {
            return 期望输出路径;
        }
    }

    /**
     * 计算一次转换实际会写入的文件路径（供界面提示使用）。
     */
    public static String 计算实际输出路径(String 输入路径, String 目标格式, boolean 覆盖) {
        return 解决命名冲突(推测输出路径(输入路径, 目标格式), 覆盖);
    }

    // ------------------------------------------------------------------
    // 转换前预览
    // ------------------------------------------------------------------

    /**
     * 解析源文件并生成只读预览，不写任何输出文件。
     *
     * @return 长度为 4 的原生字符串数组：
     *         [0] 错误信息（空串表示解析成功）
     *         [1] 摘要（含“表格 X 行 × Y 列”和树形节点数/深度）
     *         [2] 表格预览文本
     *         [3] 树形预览文本
     */
    public static String[] 生成预览(String 输入路径) {
        if (输入路径 == null || 输入路径.isBlank()) {
            return new String[]{"请选择要预览的文件。", "", "", ""};
        }
        Path 文件;
        try {
            文件 = Path.of(输入路径);
        } catch (InvalidPathException 异常) {
            return new String[]{"文件路径非法：" + 异常.getInput(), "", "", ""};
        }
        if (!Files.exists(文件)) {
            return new String[]{"源文件不存在：" + 输入路径, "", "", ""};
        }
        if (Files.isDirectory(文件)) {
            return new String[]{"源路径是文件夹，请选择具体文件：" + 输入路径, "", "", ""};
        }
        String 格式 = 识别源格式(输入路径);
        if (格式.isEmpty()) {
            return new String[]{"无法识别源文件格式：" + 输入路径, "", "", ""};
        }
        String 文本;
        try {
            文本 = 读取文本(文件);
        } catch (IOException 异常) {
            return new String[]{描述读取失败(异常, 输入路径), "", "", ""};
        }
        try {
            Object 数据 = 解析(格式, 文本);
            return 渲染预览(数据);
        } catch (转换异常 异常) {
            return new String[]{异常.getMessage(), "", "", ""};
        } catch (RuntimeException 异常) {
            异常.printStackTrace();
            return new String[]{"预览失败（内部异常）：" + 异常.getClass().getSimpleName()
                    + (异常.getMessage() == null ? "" : " - " + 异常.getMessage()), "", "", ""};
        }
    }

    private static String[] 渲染预览(Object 数据) {
        List<String> 列 = new ArrayList<>();
        List<List<String>> 行 = new ArrayList<>();

        if (数据 instanceof Map<?, ?> 映射) {
            列.add("键");
            列.add("值");
            for (Map.Entry<?, ?> 条目 : 映射.entrySet()) {
                行.add(List.of(String.valueOf(条目.getKey()), 预览单元格(条目.getValue())));
            }
        } else if (数据 instanceof List<?> 列表) {
            boolean 全为对象 = !列表.isEmpty();
            for (Object 项 : 列表) {
                if (!(项 instanceof Map<?, ?>)) {
                    全为对象 = false;
                    break;
                }
            }
            if (全为对象) {
                LinkedHashSet<String> 列集合 = new LinkedHashSet<>();
                for (Object 项 : 列表) {
                    for (Object 键 : ((Map<?, ?>) 项).keySet()) {
                        列集合.add(String.valueOf(键));
                    }
                }
                列.addAll(列集合);
                for (Object 项 : 列表) {
                    Map<?, ?> 行对象 = (Map<?, ?>) 项;
                    List<String> 显示行 = new ArrayList<>();
                    for (String 列名 : 列) {
                        显示行.add(预览单元格(行对象.get(列名)));
                    }
                    行.add(显示行);
                }
            } else {
                列.add("值");
                for (Object 项 : 列表) {
                    行.add(List.of(预览单元格(项)));
                }
            }
        } else {
            列.add("值");
            行.add(List.of(预览单元格(数据)));
        }

        int 节点数 = 预览节点数(数据);
        int 最大深度 = 预览最大深度(数据);
        String 摘要 = "表格 " + 行.size() + " 行 × " + 列.size() + " 列 ｜ 树形 "
                + 节点数 + " 个节点，最大深度 " + 最大深度 + " 层";
        return new String[]{"", 摘要, 生成表格预览(列, 行), 生成树形预览(数据)};
    }

    private static String 预览单元格(Object 值) {
        return 转单元格文本(值).replace("\r", "\\r").replace("\n", "\\n");
    }

    private static String 生成表格预览(List<String> 列, List<List<String>> 行) {
        if (列.isEmpty()) {
            return "（没有可显示的列）";
        }
        final int 最大显示列 = 16;
        final int 最大显示行 = 60;
        int 显示列数 = Math.min(列.size(), 最大显示列);
        String[] 表头 = new String[显示列数];
        int[] 宽度 = new int[显示列数];
        for (int 列号 = 0; 列号 < 显示列数; 列号++) {
            表头[列号] = 截短(列.get(列号), 28);
            宽度[列号] = 显示宽度(表头[列号]);
        }
        List<String[]> 显示行 = new ArrayList<>();
        int 实际显示行数 = Math.min(行.size(), 最大显示行);
        for (int 行号 = 0; 行号 < 实际显示行数; 行号++) {
            String[] 当前行 = new String[显示列数];
            for (int 列号 = 0; 列号 < 显示列数; 列号++) {
                String 原值 = 列号 < 行.get(行号).size() ? 行.get(行号).get(列号) : "";
                当前行[列号] = 截短(原值, 32);
                宽度[列号] = Math.max(宽度[列号], 显示宽度(当前行[列号]));
            }
            显示行.add(当前行);
        }
        StringBuilder 输出 = new StringBuilder();
        输出.append(拼接表格行(表头, 宽度)).append('\n');
        for (int 列号 = 0; 列号 < 显示列数; 列号++) {
            if (列号 > 0) {
                输出.append("-+-");
            }
            输出.append("-".repeat(Math.max(1, 宽度[列号])));
        }
        输出.append('\n');
        for (String[] 行文本 : 显示行) {
            输出.append(拼接表格行(行文本, 宽度)).append('\n');
        }
        if (行.size() > 实际显示行数) {
            输出.append("… 仅显示前 ").append(实际显示行数).append(" 行（共 ").append(行.size()).append(" 行）\n");
        }
        if (列.size() > 显示列数) {
            输出.append("… 仅显示前 ").append(显示列数).append(" 列（共 ").append(列.size()).append(" 列）\n");
        }
        return 输出.toString().stripTrailing();
    }

    private static String 拼接表格行(String[] 单元格, int[] 宽度) {
        StringBuilder 行 = new StringBuilder();
        for (int 列号 = 0; 列号 < 单元格.length; 列号++) {
            if (列号 > 0) {
                行.append(" | ");
            }
            行.append(单元格[列号]);
            行.append(" ".repeat(Math.max(0, 宽度[列号] - 显示宽度(单元格[列号]))));
        }
        return 行.toString();
    }

    private static int 显示宽度(String 文本) {
        int 宽 = 0;
        for (int i = 0; i < 文本.length(); ) {
            int 码点 = 文本.codePointAt(i);
            宽 += (码点 > 0x2E80) ? 2 : 1;
            i += Character.charCount(码点);
        }
        return 宽;
    }

    private static String 截短(String 文本, int 上限) {
        if (文本 == null) {
            return "";
        }
        if (文本.length() <= 上限) {
            return 文本;
        }
        return 文本.substring(0, Math.max(0, 上限 - 1)) + "…";
    }

    private static String 生成树形预览(Object 数据) {
        StringBuilder 输出 = new StringBuilder();
        int[] 行数 = {0};
        boolean[] 截断 = {false};
        渲染树(输出, 数据, "", 0, 行数, 截断);
        if (截断[0]) {
            输出.append("… 树形预览已截断（仅显示前 200 行或 6 层）\n");
        }
        return 输出.toString().stripTrailing();
    }

    private static void 渲染树(StringBuilder 输出, Object 值, String 名称, int 深度,
                              int[] 行数, boolean[] 截断) {
        if (行数[0] >= 200) {
            截断[0] = true;
            return;
        }
        String 缩进 = "  ".repeat(深度);
        String 前缀 = 名称.isEmpty() ? "" : 名称 + "：";
        if (值 instanceof Map<?, ?> 映射) {
            输出.append(缩进).append("- ").append(前缀).append("对象（").append(映射.size()).append(" 个字段）\n");
            行数[0]++;
            if (深度 >= 6 && !映射.isEmpty()) {
                输出.append(缩进).append("  - … 更深层省略\n");
                截断[0] = true;
                return;
            }
            for (Map.Entry<?, ?> 条目 : 映射.entrySet()) {
                渲染树(输出, 条目.getValue(), String.valueOf(条目.getKey()), 深度 + 1, 行数, 截断);
                if (截断[0]) {
                    return;
                }
            }
            return;
        }
        if (值 instanceof List<?> 列表) {
            输出.append(缩进).append("- ").append(前缀).append("数组（").append(列表.size()).append(" 项）\n");
            行数[0]++;
            if (深度 >= 6 && !列表.isEmpty()) {
                输出.append(缩进).append("  - … 更深层省略\n");
                截断[0] = true;
                return;
            }
            for (int 序号 = 0; 序号 < 列表.size(); 序号++) {
                渲染树(输出, 列表.get(序号), "[" + 序号 + "]", 深度 + 1, 行数, 截断);
                if (截断[0]) {
                    return;
                }
            }
            return;
        }
        输出.append(缩进).append("- ").append(前缀)
                .append(截短(预览单元格(值), 68)).append('\n');
        行数[0]++;
    }

    private static int 预览节点数(Object 值) {
        if (值 instanceof Map<?, ?> 映射) {
            int 数量 = 1;
            for (Object 子 : 映射.values()) {
                数量 += 预览节点数(子);
            }
            return 数量;
        }
        if (值 instanceof List<?> 列表) {
            int 数量 = 1;
            for (Object 子 : 列表) {
                数量 += 预览节点数(子);
            }
            return 数量;
        }
        return 1;
    }

    private static int 预览最大深度(Object 值) {
        if (值 instanceof Map<?, ?> 映射) {
            int 最大子 = 0;
            for (Object 子 : 映射.values()) {
                最大子 = Math.max(最大子, 预览最大深度(子));
            }
            return 1 + 最大子;
        }
        if (值 instanceof List<?> 列表) {
            int 最大子 = 0;
            for (Object 子 : 列表) {
                最大子 = Math.max(最大子, 预览最大深度(子));
            }
            return 1 + 最大子;
        }
        return 0;
    }

    // ------------------------------------------------------------------
    // 转换接口
    // ------------------------------------------------------------------

    /**
     * 按源文件所在目录与目标格式自动决定输出路径并转换。
     *
     * @return 空字符串表示成功；否则是中文错误信息
     */
    public static String 按格式转换(String 输入路径, String 目标格式, boolean 覆盖) {
        String 输出路径 = 推测输出路径(输入路径, 目标格式);
        if (输出路径.isEmpty()) {
            return "无法推断输出路径，请检查源文件路径与目标格式。";
        }
        return 转换(输入路径, 输出路径, 覆盖);
    }

    /**
     * 转换主接口：把源文件转换为目标格式并写入指定路径。
     *
     * @param 输入路径 源文件路径
     * @param 输出路径 期望的输出路径（同目录冲突时可能被自动改名）
     * @param 覆盖     目标已存在时是否直接覆盖
     * @return 空字符串表示成功；否则是中文错误信息
     */
    public static String 转换(String 输入路径, String 输出路径, boolean 覆盖) {
        try {
            return 执行转换(输入路径, 输出路径, 覆盖);
        } catch (转换异常 异常) {
            // 只有 IO 类问题（权限、占用、路径非法）才把底层堆栈打到终端；
            // 用户输入格式错误属于预期情况，堆栈刷屏没有意义。
            Throwable 原因 = 异常.getCause();
            if (原因 instanceof IOException) {
                原因.printStackTrace();
            }
            return 异常.getMessage();
        } catch (InvalidPathException 异常) {
            异常.printStackTrace();
            return "文件路径非法：" + 异常.getInput();
        } catch (IOException 异常) {
            异常.printStackTrace();
            return "文件读写失败：" + 异常.getMessage();
        } catch (RuntimeException 异常) {
            异常.printStackTrace();
            return "转换失败（内部异常）：" + 异常.getClass().getSimpleName()
                    + (异常.getMessage() == null ? "" : " - " + 异常.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // 内部实现
    // ------------------------------------------------------------------

    /** 真正执行转换的流程 */
    private static String 执行转换(String 输入路径, String 输出路径, boolean 覆盖)
            throws 转换异常, IOException {

        if (输入路径 == null || 输入路径.isBlank()) {
            throw new 转换异常("请选择要转换的文件。");
        }
        if (输出路径 == null || 输出路径.isBlank()) {
            throw new 转换异常("输出路径为空，无法转换。");
        }

        Path 源文件 = Path.of(输入路径);
        if (!Files.exists(源文件)) {
            throw new 转换异常("源文件不存在：" + 输入路径);
        }
        if (Files.isDirectory(源文件)) {
            throw new 转换异常("源路径是文件夹，请选择具体文件：" + 输入路径);
        }

        String 源格式 = 识别源格式(输入路径);
        String 目标格式 = FormatCatalog.根据文件名推断格式(输出路径);

        // 先拦住「输出就是源文件本身」这种自毁式操作，再谈格式合法性
        Path 期望输出 = Path.of(输出路径);
        if (源文件.toAbsolutePath().normalize().equals(期望输出.toAbsolutePath().normalize())) {
            throw new 转换异常("输出路径不能与源文件相同。");
        }

        String 校验结果 = 校验(源格式, 目标格式);
        if (!校验结果.isEmpty()) {
            throw new 转换异常(校验结果);
        }

        Path 最终输出 = Path.of(解决命名冲突(输出路径, 覆盖));
        if (最终输出.getParent() != null) {
            try {
                Files.createDirectories(最终输出.getParent());
            } catch (IOException 异常) {
                throw new 转换异常(描述写入失败(异常, 最终输出.toString()), 异常);
            }
        }

        String 源文本;
        try {
            源文本 = 读取文本(源文件);
        } catch (IOException 异常) {
            throw new 转换异常(描述读取失败(异常, 输入路径), 异常);
        }

        Object 数据 = 解析(源格式, 源文本);
        String 目标文本 = 序列化(目标格式, 数据);

        // 覆盖已有目标前先把旧内容备份；解析/序列化都成功后才动原文件，
        // 这样格式错误不会留下无意义的 .jone.bak。
        if (覆盖 && Files.exists(最终输出)) {
            if (Files.isDirectory(最终输出)) {
                throw new 转换异常("目标路径是一个文件夹，无法覆盖：" + 最终输出);
            }
            try {
                Files.copy(最终输出, Path.of(备份路径(最终输出.toString())),
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException 异常) {
                throw new 转换异常("备份原文件失败：" + 最终输出 + "（" + 异常.getMessage() + "）", 异常);
            }
        }

        try {
            Files.writeString(最终输出, 目标文本, StandardCharsets.UTF_8);
        } catch (IOException 异常) {
            throw new 转换异常(描述写入失败(异常, 最终输出.toString()), 异常);
        }
        return "";
    }

    /**
     * 把读取阶段的 IO 异常翻译成用户能照着处理的中文提示。
     *
     * @param 异常     原始异常
     * @param 源路径   读取的源文件路径
     */
    static String 描述读取失败(IOException 异常, String 源路径) {
        if (异常 instanceof java.nio.file.AccessDeniedException) {
            return "无权限读取该文件：" + 源路径 + "（文件被占用、只读或权限不足，请复制到有权限的目录后重试）";
        }
        if (异常 instanceof java.nio.file.NoSuchFileException) {
            return "源文件不存在：" + 源路径;
        }
        return "读取源文件失败：" + 源路径 + "（" + 异常.getMessage() + "）";
    }

    /**
     * 把写入阶段的 IO 异常翻译成用户能照着处理的中文提示。
     *
     * 注意：这里不做任何路径白名单或权限预判，写入永远直接交给 Files.writeString；
     * 本方法只负责在系统真的拒绝之后，把原因说清楚。
     *
     * @param 异常     原始异常
     * @param 目标路径 期望写入的文件路径
     */
    static String 描述写入失败(IOException 异常, String 目标路径) {
        if (异常 instanceof java.nio.file.AccessDeniedException) {
            Path 目标 = Path.of(目标路径);
            if (Files.exists(目标)) {
                return "无权限覆盖该文件：" + 目标路径 + "（文件只读或被其他程序占用，请关闭占用程序后重试）";
            }
            Path 目录 = 目标.getParent();
            String 目录文本 = 目录 == null ? 目标路径 : 目录.toString();
            if (com.jone.util.运行环境诊断.是否为受限环境()) {
                return "无权限写入该目录：" + 目录文本
                        + "（" + com.jone.util.运行环境诊断.环境说明()
                        + "；请改用普通 PowerShell 窗口启动，或双击项目根目录的 启动Jone.cmd）";
            }
            return "无权限写入该目录：" + 目录文本
                    + "（系统拒绝写入，请换到有权限的目录，例如项目内的 test_data）";
        }
        if (异常 instanceof java.nio.file.FileAlreadyExistsException) {
            return "目标路径的上层不是文件夹，无法写入：" + 目标路径;
        }
        if (异常 instanceof java.nio.file.FileSystemException 文件异常 && 文件异常.getReason() != null) {
            return "写入文件失败：" + 目标路径 + "（" + 文件异常.getReason() + "）";
        }
        return "写入文件失败：" + 目标路径 + "（" + 异常.getMessage() + "）";
    }

    /** 读取文本并剥离 UTF-8 BOM */
    private static String 读取文本(Path 文件) throws IOException {
        String 文本 = Files.readString(文件, StandardCharsets.UTF_8);
        if (!文本.isEmpty() && 文本.charAt(0) == '\uFEFF') {
            return 文本.substring(1);
        }
        return 文本;
    }

    /** 按格式把文本解析为原生数据结构 */
    private static Object 解析(String 格式, String 文本) throws 转换异常 {
        return switch (格式) {
            case FormatCatalog.CSV -> 解析CSV(文本);
            case FormatCatalog.JSON -> JsonCodec.解析(文本);
            case FormatCatalog.YAML -> YamlCodec.解析(文本);
            case FormatCatalog.TOML -> TomlCodec.解析(文本);
            case FormatCatalog.XML -> XmlCodec.解析(文本);
            case FormatCatalog.PROPERTIES -> PropertiesCodec.解析(文本);
            case FormatCatalog.INI -> IniCodec.解析(文本);
            default -> throw new 转换异常("不支持的源格式：" + 格式);
        };
    }

    /**
     * CSV 解析：第一行作为表头，其余行转换为「键值对象」，
     * 这样 CSV、JSON、YAML 三条链路共用同一种数据结构。
     */
    private static Object 解析CSV(String 文本) throws 转换异常 {
        List<List<String>> 表格 = CsvCodec.解析(文本);
        if (表格.isEmpty()) {
            throw new 转换异常("CSV 内容为空，无法解析。");
        }

        // 计算最大列数：允许后续行比表头更宽，多出来的列自动补名
        int 列数 = 0;
        for (List<String> 行 : 表格) {
            列数 = Math.max(列数, 行.size());
        }
        if (列数 == 0) {
            throw new 转换异常("CSV 内容为空，无法解析。");
        }

        // 归一化表头：空表头补「列N」，重名追加序号，避免字段互相覆盖
        List<String> 原始表头 = 表格.get(0);
        List<String> 表头 = new ArrayList<>(列数);
        Set<String> 已用名称 = new java.util.HashSet<>();
        for (int 列 = 0; 列 < 列数; 列++) {
            String 名称 = 列 < 原始表头.size() ? 原始表头.get(列).trim() : "";
            if (名称.isEmpty()) {
                名称 = "列" + (列 + 1);
            }
            String 唯一名称 = 名称;
            int 序号 = 2;
            while (!已用名称.add(唯一名称)) {
                唯一名称 = 名称 + "_" + 序号;
                序号++;
            }
            表头.add(唯一名称);
        }

        List<Map<String, Object>> 行对象列表 = new ArrayList<>();
        for (int 行号 = 1; 行号 < 表格.size(); 行号++) {
            List<String> 行 = 表格.get(行号);
            // 跳过纯空行
            if (行.size() == 1 && 行.get(0).isBlank()) {
                continue;
            }
            Map<String, Object> 行对象 = new LinkedHashMap<>();
            for (int 列 = 0; 列 < 表头.size(); 列++) {
                String 值 = 列 < 行.size() ? 行.get(列) : "";
                行对象.put(表头.get(列), 值);
            }
            行对象列表.add(行对象);
        }
        return 行对象列表;
    }

    /** 按目标格式序列化数据结构 */
    private static String 序列化(String 格式, Object 数据) throws 转换异常 {
        return switch (格式) {
            case FormatCatalog.CSV -> 生成CSV(数据);
            case FormatCatalog.JSON -> JsonCodec.生成(数据);
            case FormatCatalog.YAML -> YamlCodec.生成(数据);
            case FormatCatalog.TOML -> TomlCodec.生成(数据);
            case FormatCatalog.XML -> XmlCodec.生成(数据);
            case FormatCatalog.PROPERTIES -> PropertiesCodec.生成(数据);
            case FormatCatalog.INI -> IniCodec.生成(数据);
            default -> throw new 转换异常("不支持的目标格式：" + 格式);
        };
    }

    /** 把「行列表」结构生成为 CSV 文本 */
    private static String 生成CSV(Object 数据) throws 转换异常 {
        List<Map<String, Object>> 行列表 = 提取表格(数据);

        Set<String> 表头集合 = new LinkedHashSet<>();
        for (Map<String, Object> 行 : 行列表) {
            表头集合.addAll(行.keySet());
        }
        if (表头集合.isEmpty()) {
            throw new 转换异常("没有可写入 CSV 的字段。");
        }
        List<String> 表头 = new ArrayList<>(表头集合);

        List<List<String>> 表格 = new ArrayList<>();
        表格.add(表头);
        for (Map<String, Object> 行 : 行列表) {
            List<String> 字段行 = new ArrayList<>(表头.size());
            for (String 列名 : 表头) {
                字段行.add(转单元格文本(行.get(列名)));
            }
            表格.add(字段行);
        }
        return CsvCodec.生成(表格, true);
    }

    /** 把解析结果规整为「每行一个键值表」的表格结构 */
    private static List<Map<String, Object>> 提取表格(Object 数据) throws 转换异常 {
        if (数据 == null) {
            throw new 转换异常("内容为空，没有可转换的数据。");
        }
        // TOML/Properties/INI 没有顶层数组，对象数组会包在唯一的 items（或其他单字段）下面。
        if (数据 instanceof Map<?, ?> 单表 && 单表.size() == 1) {
            Object 唯一值 = 单表.values().iterator().next();
            if (唯一值 instanceof List<?>) {
                数据 = 唯一值;
            }
        }
        if (!(数据 instanceof List<?> 列表)) {
            throw new 转换异常("转换为 CSV 要求根节点是对象数组，当前内容是 "
                    + 描述类型(数据.getClass().getName()) + "。");
        }
        if (列表.isEmpty()) {
            throw new 转换异常("数组为空，没有可转换的数据行。");
        }
        List<Map<String, Object>> 结果 = new ArrayList<>(列表.size());
        int 序号 = 0;
        for (Object 项 : 列表) {
            序号++;
            if (!(项 instanceof Map<?, ?> 映射)) {
                throw new 转换异常("数组第 " + 序号 + " 项不是对象，无法写入 CSV。");
            }
            Map<String, Object> 行 = new LinkedHashMap<>();
            for (Map.Entry<?, ?> 条目 : 映射.entrySet()) {
                行.put(String.valueOf(条目.getKey()), 条目.getValue());
            }
            结果.add(行);
        }
        return 结果;
    }

    /** 把任意单元格值转为 CSV 文本 */
    private static String 转单元格文本(Object 值) {
        if (值 == null) {
            return "";
        }
        if (值 instanceof String 文本) {
            return 文本;
        }
        if (值 instanceof Boolean 布尔值) {
            return 布尔值 ? "true" : "false";
        }
        if (值 instanceof Double 小数) {
            if (!小数.isNaN() && !小数.isInfinite() && 小数 == Math.floor(小数)) {
                return String.valueOf(小数.longValue());
            }
            return String.valueOf(小数);
        }
        if (值 instanceof BigDecimal 精确小数) {
            return 精确小数.toPlainString();
        }
        if (值 instanceof Number || 值 instanceof Character) {
            return String.valueOf(值);
        }
        if (值 instanceof Map<?, ?> || 值 instanceof List<?>) {
            return 紧凑输出器.toJson(值);
        }
        return String.valueOf(值);
    }

    /** 用于错误提示的类型说明 */
    private static String 描述类型(String 类型名) {
        return switch (类型名) {
            case "java.util.LinkedHashMap", "java.util.HashMap", "java.util.LinkedTreeMap" -> "对象（JSON 大括号或 YAML 映射）";
            case "java.lang.String" -> "字符串";
            case "java.lang.Long", "java.lang.Integer", "java.lang.Double", "java.math.BigDecimal" -> "数字";
            case "java.lang.Boolean" -> "布尔值";
            default -> "类型 " + 类型名;
        };
    }
}
