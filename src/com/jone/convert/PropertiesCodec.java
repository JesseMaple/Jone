package com.jone.convert;

import java.io.IOException;
import java.io.StringReader;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/**
 * Java Properties 编解码器。
 *
 * - 解析使用 JDK 的 Properties.load(Reader)，支持标准反斜杠转义、Unicode 转义与续行；
 * - 点号键（a.b.c）会还原为嵌套结构，数字路径段（items.0.name）还原为数组；
 * - Properties 的值本质上全部是字符串，写回时不会猜数字/布尔类型；
 * - 写出使用固定格式 key = value（不写时间戳注释），中文保持 UTF-8 原样。
 */
final class PropertiesCodec {

    private PropertiesCodec() {
        throw new UnsupportedOperationException("工具类禁止实例化");
    }

    static Object 解析(String 文本) throws 转换异常 {
        if (文本 == null || 文本.isBlank()) {
            return new LinkedHashMap<String, Object>();
        }
        Properties 属性 = new Properties();
        try (StringReader 读取器 = new StringReader(文本)) {
            属性.load(读取器);
        } catch (IOException | IllegalArgumentException 异常) {
            throw new 转换异常("Properties 格式非法：" + 异常.getMessage(), 异常);
        }

        Map<String, String> 扁平 = new TreeMap<>();
        for (String 名 : 属性.stringPropertyNames()) {
            扁平.put(名, 属性.getProperty(名));
        }
        return FlatKeyValues.还原(new LinkedHashMap<>(扁平));
    }

    static String 生成(Object 数据) throws 转换异常 {
        Map<String, String> 扁平 = FlatKeyValues.扁平化(数据);
        StringBuilder 输出 = new StringBuilder();
        for (Map.Entry<String, String> 条目 : 扁平.entrySet()) {
            输出.append(转义(条目.getKey(), true))
                    .append(" = ")
                    .append(转义(条目.getValue(), false))
                    .append('\n');
        }
        return 输出.toString();
    }

    /** 按 Java Properties 的规则转义键/值；值只转义开头的空格和必须的换行。 */
    private static String 转义(String 文本, boolean 是键) {
        StringBuilder 输出 = new StringBuilder();
        boolean 值开头 = !是键;
        for (int i = 0; i < 文本.length(); i++) {
            char 字符 = 文本.charAt(i);
            switch (字符) {
                case '\\' -> 输出.append("\\\\");
                case '\n' -> 输出.append("\\n");
                case '\r' -> 输出.append("\\r");
                case '\t' -> 输出.append("\\t");
                case '\f' -> 输出.append("\\f");
                case ' ' -> {
                    if (是键 || 值开头) {
                        输出.append("\\ ");
                    } else {
                        输出.append(' ');
                    }
                }
                case '=', ':', '#', '!' -> {
                    if (是键) {
                        输出.append('\\').append(字符);
                    } else {
                        输出.append(字符);
                    }
                }
                default -> 输出.append(字符);
            }
            if (值开头 && 字符 != ' ') {
                值开头 = false;
            }
        }
        return 输出.toString();
    }
}
