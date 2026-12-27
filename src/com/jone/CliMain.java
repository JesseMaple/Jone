package com.jone;

import com.jone.convert.ConversionService;
import com.jone.convert.FormatCatalog;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Jone 命令行入口：不开 JavaFX 窗口，供脚本、批处理和 CI 调用。
 *
 * 命令：
 *   jone convert <文件或文件夹...> --to <格式> [--output <文件>] [--overwrite]
 *   jone preview <文件> [--tree]
 *   jone undo <被覆盖的目标文件>
 *   jone formats
 *   jone help
 *
 * 返回码：0 = 全部成功/无错误；1 = 转换或撤销失败；2 = 命令参数错误。
 * 命令行模式不读写 config.json，也不会弹任何 GUI 对话框。
 */
public final class CliMain {

    private static final String 用法 = String.join("\n",
            "Jone 命令行模式",
            "",
            "用法：",
            "  jone convert <文件或文件夹...> --to <格式> [--output <文件>] [--overwrite]",
            "  jone preview <文件> [--tree]",
            "  jone undo <被覆盖的目标文件>",
            "  jone formats",
            "  jone help",
            "",
            "convert 选项：",
            "  --to, -t <格式>       目标格式：CSV / JSON / YAML / TOML / XML / PROPERTIES / INI",
            "  --output, -o <文件>   仅单文件可用；不指定则输出到源文件同目录、同主名",
            "  --overwrite, -f       覆盖已有目标（覆盖前自动备份为 .jone.bak）；默认不覆盖并自动加序号",
            "",
            "preview 选项：",
            "  --tree                显示树形预览；默认显示摘要 + 表格预览",
            "",
            "示例：",
            "  jone convert 学生.csv --to json --output 学生.json",
            "  jone convert 配置.yaml --to toml --overwrite",
            "  jone convert .\\test_data --to json",
            "  jone preview 配置.json --tree",
            "  jone undo 学生.json",
            "",
            "说明：命令行模式不读写 config.json；批量/文件夹输入不需要 --output，结果写到各源文件同目录。",
            "      覆盖默认自动备份；退出码 0 成功，1 转换/撤销失败，2 参数错误。");

    private CliMain() {
        throw new UnsupportedOperationException("工具类禁止实例化");
    }

    public static void main(String[] 参数) {
        int 状态 = 运行(参数, System.out, System.err);
        if (状态 != 0) {
            System.exit(状态);
        }
    }

    /**
     * 可测试的命令入口：把输出写到指定 PrintStream，返回退出码。
     */
    static int 运行(String[] 参数, PrintStream 输出, PrintStream 错误) {
        if (参数 == null || 参数.length == 0) {
            输出.println(用法);
            return 0;
        }
        String 命令 = 参数[0].toLowerCase(Locale.ROOT);
        if ("help".equals(命令) || "--help".equals(命令) || "-h".equals(命令) || "/?".equals(命令)) {
            输出.println(用法);
            return 0;
        }
        if ("formats".equals(命令)) {
            显示格式(输出);
            return 0;
        }
        if ("preview".equals(命令)) {
            return 执行预览(参数, 输出, 错误);
        }
        if ("convert".equals(命令)) {
            return 执行转换(参数, 输出, 错误);
        }
        if ("undo".equals(命令)) {
            return 执行撤销(参数, 输出, 错误);
        }
        错误.println("未知命令：" + 参数[0]);
        错误.println("用 `jone help` 查看用法。");
        return 2;
    }

    private static void 显示格式(PrintStream 输出) {
        输出.println("支持的格式：");
        for (String 格式 : FormatCatalog.全部格式()) {
            String[] 后缀们 = FormatCatalog.全部后缀(格式);
            StringBuilder 后缀文本 = new StringBuilder();
            for (String 后缀 : 后缀们) {
                if (后缀文本.length() > 0) {
                    后缀文本.append(" / ");
                }
                后缀文本.append("*.").append(后缀);
            }
            输出.printf("  %-10s  %s%n", 格式, 后缀文本);
        }
    }

    private static int 执行预览(String[] 参数, PrintStream 输出, PrintStream 错误) {
        List<String> 文件们 = new ArrayList<>();
        boolean 树形 = false;
        for (int i = 1; i < 参数.length; i++) {
            String 项 = 参数[i];
            if ("--help".equals(项) || "-h".equals(项)) {
                输出.println(用法);
                return 0;
            }
            if ("--tree".equals(项)) {
                树形 = true;
            } else if ("--table".equals(项)) {
                树形 = false;
            } else if (项.startsWith("-")) {
                错误.println("未知选项：" + 项);
                return 2;
            } else {
                文件们.add(项);
            }
        }
        if (文件们.size() != 1) {
            错误.println("preview 需要且只能指定一个文件。");
            return 2;
        }
        String[] 预览 = ConversionService.生成预览(文件们.get(0));
        if (预览[0] != null && !预览[0].isEmpty()) {
            错误.println(预览[0]);
            return 1;
        }
        输出.println(预览[1]);
        输出.println(树形 ? 预览[3] : 预览[2]);
        return 0;
    }

    private static int 执行转换(String[] 参数, PrintStream 输出, PrintStream 错误) {
        List<String> 输入参数 = new ArrayList<>();
        String 目标参数 = null;
        String 输出参数 = null;
        boolean 覆盖 = false;

        for (int i = 1; i < 参数.length; i++) {
            String 项 = 参数[i];
            if ("--".equals(项)) {
                for (int j = i + 1; j < 参数.length; j++) {
                    输入参数.add(参数[j]);
                }
                break;
            }
            if ("--help".equals(项) || "-h".equals(项)) {
                输出.println(用法);
                return 0;
            }
            if ("--to".equals(项) || "-t".equals(项)) {
                if (i + 1 >= 参数.length) {
                    错误.println("选项 " + 项 + " 缺少目标格式。");
                    return 2;
                }
                目标参数 = 参数[++i];
                continue;
            }
            if (项.startsWith("--to=")) {
                目标参数 = 项.substring("--to=".length());
                continue;
            }
            if ("--output".equals(项) || "-o".equals(项)) {
                if (i + 1 >= 参数.length) {
                    错误.println("选项 " + 项 + " 缺少输出路径。");
                    return 2;
                }
                输出参数 = 参数[++i];
                continue;
            }
            if (项.startsWith("--output=")) {
                输出参数 = 项.substring("--output=".length());
                continue;
            }
            if ("--overwrite".equals(项) || "-f".equals(项) || "--force".equals(项)) {
                覆盖 = true;
                continue;
            }
            if (项.startsWith("-")) {
                错误.println("未知选项：" + 项);
                return 2;
            }
            输入参数.add(项);
        }

        if (目标参数 == null || 目标参数.isBlank()) {
            错误.println("缺少目标格式：请使用 --to <格式>。");
            return 2;
        }
        String 目标格式 = FormatCatalog.标准格式名(目标参数);
        if (目标格式.isEmpty()) {
            错误.println("不支持的目标格式：" + 目标参数 + "（支持：" + String.join(" / ", FormatCatalog.全部格式()) + "）");
            return 2;
        }
        if (输入参数.isEmpty()) {
            错误.println("convert 至少需要一个输入文件或文件夹。");
            return 2;
        }

        // 先展开并校验所有输入，避免做到一半才发现路径写错。
        Set<String> 展开输入 = new LinkedHashSet<>();
        for (String 原始 : 输入参数) {
            try {
                Path 路径 = Path.of(原始).toAbsolutePath().normalize();
                if (!Files.exists(路径)) {
                    错误.println("输入不存在：" + 原始);
                    return 1;
                }
                if (Files.isDirectory(路径)) {
                    String[] 找到 = ConversionService.扫描目录(路径.toString());
                    if (找到.length == 0) {
                        错误.println("文件夹内没有受支持格式的文件：" + 原始);
                        return 1;
                    }
                    for (String 文件 : 找到) {
                        展开输入.add(文件);
                    }
                } else {
                    展开输入.add(路径.toString());
                }
            } catch (InvalidPathException 异常) {
                错误.println("路径非法：" + 原始);
                return 1;
            }
        }
        if (展开输入.isEmpty()) {
            错误.println("没有可转换的输入文件。");
            return 1;
        }

        String 指定输出 = null;
        if (输出参数 != null) {
            if (展开输入.size() != 1) {
                错误.println("--output 仅适用于单个输入文件；批量或文件夹转换会输出到各源文件同目录。");
                return 2;
            }
            try {
                指定输出 = Path.of(输出参数).toAbsolutePath().normalize().toString();
            } catch (InvalidPathException 异常) {
                错误.println("输出路径非法：" + 输出参数);
                return 1;
            }
        }

        int 成功数 = 0;
        int 跳过数 = 0;
        int 失败数 = 0;
        for (String 输入 : 展开输入) {
            String 源格式 = ConversionService.识别源格式(输入);
            if (源格式.isEmpty()) {
                错误.println("失败：" + 输入 + "：无法识别源格式。");
                失败数++;
                continue;
            }
            if (源格式.equals(目标格式)) {
                输出.println("跳过：" + 输入 + "（源格式与目标格式相同：" + 源格式 + "）");
                跳过数++;
                continue;
            }
            String 期望输出 = 指定输出 != null
                    ? 指定输出 : ConversionService.推测输出路径(输入, 目标格式);
            if (期望输出 == null || 期望输出.isBlank()) {
                错误.println("失败：" + 输入 + "：无法推断输出路径。");
                失败数++;
                continue;
            }
            String 实际输出 = ConversionService.解决命名冲突(期望输出, 覆盖);
            boolean 原目标存在 = false;
            try {
                原目标存在 = Files.exists(Path.of(实际输出));
            } catch (InvalidPathException 忽略) {
                // 交给 Convert 返回路径错误
            }
            String 错误信息;
            try {
                错误信息 = ConversionService.转换(输入, 实际输出, 覆盖);
            } catch (RuntimeException 异常) {
                错误信息 = "转换失败（内部异常）：" + 异常.getClass().getSimpleName();
            }
            if (错误信息 == null || 错误信息.isEmpty()) {
                成功数++;
                输出.println("成功：" + 输入 + " -> " + 实际输出);
                if (覆盖 && 原目标存在 && ConversionService.存在备份(实际输出)) {
                    输出.println("  备份：" + ConversionService.备份路径(实际输出)
                            + "（恢复可用：jone undo \"" + 实际输出 + "\"）");
                }
            } else {
                失败数++;
                错误.println("失败：" + 输入 + "：" + 错误信息);
            }
        }
        输出.println("完成：成功 " + 成功数 + "，跳过 " + 跳过数 + "，失败 " + 失败数 + "。");
        return 失败数 == 0 ? 0 : 1;
    }

    private static int 执行撤销(String[] 参数, PrintStream 输出, PrintStream 错误) {
        if (参数.length != 2) {
            错误.println("undo 需要且只能指定一个被覆盖的目标文件。");
            return 2;
        }
        String 目标 = 参数[1];
        String 错误信息 = ConversionService.撤销覆盖(目标);
        if (错误信息 == null || 错误信息.isEmpty()) {
            输出.println("已撤销覆盖：" + 目标);
            return 0;
        }
        错误.println(错误信息);
        return 1;
    }
}
