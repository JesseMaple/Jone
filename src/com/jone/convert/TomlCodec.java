package com.jone.convert;

import org.tomlj.Toml;
import org.tomlj.TomlArray;
import org.tomlj.TomlParseError;
import org.tomlj.TomlParseResult;
import org.tomlj.TomlTable;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * TOML 编解码器（使用 tomlj 解析与生成）。
 *
 * 映射约定：
 * - TOML 文档根节点总是映射（对象）；如果源数据的根是数组，会包一层 {@code items} 键；
 * - TOML 的日期/时间对象统一转为字符串，切回 CSV/JSON 时作为字符串处理；
 * - TOML 没有 null，遇到 null 值会返回中文错误而不是悄悄删字段。
 */
final class TomlCodec {

    private TomlCodec() {
        throw new UnsupportedOperationException("工具类禁止实例化");
    }

    /** 解析 TOML 文本为 Map / List / 标量组成的原生结构。 */
    static Object 解析(String 文本) throws 转换异常 {
        if (文本 == null || 文本.isBlank()) {
            throw new 转换异常("TOML 内容为空，无法解析。");
        }
        TomlParseResult 结果 = Toml.parse(文本);
        if (结果.hasErrors()) {
            TomlParseError 首个 = 结果.errors().isEmpty() ? null : 结果.errors().get(0);
            String 原因 = 首个 == null || 首个.getMessage() == null
                    ? "语法错误" : 首个.getMessage();
            throw new 转换异常("TOML 格式非法：" + 原因);
        }
        return 转原生(结果);
    }

    private static Object 转原生(Object 值) {
        if (值 instanceof TomlTable 表) {
            Map<String, Object> 映射 = new LinkedHashMap<>();
            for (Map.Entry<String, Object> 条目 : 表.entrySet()) {
                映射.put(条目.getKey(), 转原生(条目.getValue()));
            }
            return 映射;
        }
        if (值 instanceof TomlArray 数组) {
            List<Object> 列表 = new ArrayList<>();
            for (Object 元素 : 数组.toList()) {
                列表.add(转原生(元素));
            }
            return 列表;
        }
        if (值 instanceof TemporalAccessor) {
            return 值.toString();
        }
        if (值 instanceof BigInteger 大整数) {
            return 大整数;
        }
        if (值 instanceof BigDecimal 高精小数) {
            return 高精小数;
        }
        return 值;
    }

    /** 把原生结构生成为 TOML 文本。 */
    static String 生成(Object 数据) throws 转换异常 {
        if (数据 == null) {
            throw new 转换异常("TOML 要求根节点是对象（映射）或对象数组，当前内容为空。");
        }
        if (!(数据 instanceof Map<?, ?>)) {
            if (数据 instanceof List<?>) {
                // TOML 顶层必须是表；用 items 数组表承接 CSV/JSON 的根数组。
                数据 = Map.of("items", 数据);
            } else {
                throw new 转换异常("TOML 要求根节点是对象（映射）或对象数组；当前是标量，无法转换。");
            }
        }
        try {
            String 文本 = Toml.toToml(数据);
            return 文本 == null ? "" : 文本;
        } catch (IllegalArgumentException 异常) {
            String 原因 = 异常.getMessage() == null ? "内容包含 TOML 不支持的值" : 异常.getMessage();
            throw new 转换异常("TOML 生成失败：" + 原因, 异常);
        }
    }
}
