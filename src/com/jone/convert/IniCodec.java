package com.jone.convert;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * INI 编解码器（常见 [section] + key=value 语法）。
 *
 * - 支持整行 ; 或 # 注释、空行、任意层级节前缀；
 * - 点号继续表示嵌套（[server] 下的 host 等价于 server.host），数字段可还原数组；
 * - 不支持续行与内联注释；含换行的值会返回明确中文错误；
 * - 所有值都是字符串，写回不会猜类型。
 */
final class IniCodec {

    private IniCodec() {
        throw new UnsupportedOperationException("工具类禁止实例化");
    }

    static Object 解析(String 文本) throws 转换异常 {
        Map<String, String> 扁平 = new LinkedHashMap<>();
        if (文本 == null || 文本.isBlank()) {
            return FlatKeyValues.还原(扁平);
        }
        String[] 行们 = 文本.split("\\R", -1);
        String 当前节 = "";
        for (int 行号 = 1; 行号 <= 行们.length; 行号++) {
            String 行 = 行们[行号 - 1].strip();
            if (行.isEmpty() || 行.startsWith(";") || 行.startsWith("#")) {
                continue;
            }
            if (行.startsWith("[")) {
                if (!行.endsWith("]") || 行.length() < 3) {
                    throw new 转换异常("INI 格式非法：第 " + 行号 + " 行的节名缺少右方括号。");
                }
                String 节 = 行.substring(1, 行.length() - 1).strip();
                if (节.isEmpty()) {
                    throw new 转换异常("INI 格式非法：第 " + 行号 + " 行的节名为空。");
                }
                if (节.contains("[") || 节.contains("]")) {
                    throw new 转换异常("INI 格式非法：第 " + 行号 + " 行的节名包含方括号。");
                }
                当前节 = 节;
                continue;
            }
            int 等号 = 行.indexOf('=');
            if (等号 <= 0) {
                throw new 转换异常("INI 格式非法：第 " + 行号 + " 行缺少 key=value。");
            }
            String 键 = 行.substring(0, 等号).strip();
            String 值 = 行.substring(等号 + 1).strip();
            if (键.isEmpty()) {
                throw new 转换异常("INI 格式非法：第 " + 行号 + " 行的键为空。");
            }
            String 完整键 = 当前节.isEmpty() ? 键 : 当前节 + "." + 键;
            扁平.put(完整键, 值);
        }
        return FlatKeyValues.还原(扁平);
    }

    static String 生成(Object 数据) throws 转换异常 {
        Map<String, String> 扁平 = FlatKeyValues.扁平化(数据);
        StringBuilder 根标量 = new StringBuilder();
        Map<String, List<String[]>> 分组 = new LinkedHashMap<>();

        for (Map.Entry<String, String> 条目 : 扁平.entrySet()) {
            String 键 = 条目.getKey();
            String 值 = 条目.getValue();
            if (值.indexOf('\n') >= 0 || 值.indexOf('\r') >= 0) {
                throw new 转换异常("INI 生成失败：字段 " + 键 + " 的值包含换行，INI 不支持多行值。");
            }
            int 点位置 = 键.indexOf('.');
            if (点位置 < 0) {
                校验根键(键);
                根标量.append(键).append(" = ").append(值).append('\n');
                continue;
            }
            String 节 = 键.substring(0, 点位置);
            String 字段 = 键.substring(点位置 + 1);
            校验节名(节);
            校验节内键(字段);
            分组.computeIfAbsent(节, 忽略 -> new ArrayList<>()).add(new String[]{字段, 值});
        }

        StringBuilder 输出 = new StringBuilder(根标量);
        for (Map.Entry<String, List<String[]>> 条目 : 分组.entrySet()) {
            if (输出.length() > 0) {
                输出.append('\n');
            }
            输出.append('[').append(条目.getKey()).append("]\n");
            for (String[] 字段 : 条目.getValue()) {
                输出.append(字段[0]).append(" = ").append(字段[1]).append('\n');
            }
        }
        return 输出.toString();
    }

    private static void 校验根键(String 键) throws 转换异常 {
        if (键.isEmpty() || 键.indexOf('=') >= 0 || 键.indexOf('\n') >= 0 || 键.indexOf('\r') >= 0) {
            throw new 转换异常("INI 生成失败：根键无法表示：" + 键);
        }
    }

    private static void 校验节名(String 节) throws 转换异常 {
        if (节.isEmpty() || 节.indexOf('[') >= 0 || 节.indexOf(']') >= 0
                || 节.indexOf('\n') >= 0 || 节.indexOf('\r') >= 0) {
            throw new 转换异常("INI 生成失败：无法表示节名：" + 节);
        }
    }

    private static void 校验节内键(String 键) throws 转换异常 {
        if (键.isEmpty() || 键.indexOf('=') >= 0 || 键.indexOf('\n') >= 0 || 键.indexOf('\r') >= 0) {
            throw new 转换异常("INI 生成失败：无法表示字段名：" + 键);
        }
    }
}
