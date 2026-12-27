package com.jone.convert;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Properties / INI 共用的扁平键值映射工具。
 *
 * 约定：嵌套对象的键用点号连接（server.host、theme.presetId），
 * 数组用从 0 开始的数字段（items.0.name、items.1.name）。
 * 解析时，连续 0..n-1 的数字键会还原成 List；所有值都是字符串，这是
 * Properties/INI 本身的语义（不会凭空猜数字或布尔类型）。
 */
final class FlatKeyValues {

    private FlatKeyValues() {
        throw new UnsupportedOperationException("工具类禁止实例化");
    }

    /**
     * 把任意 Map / List 结构扁平化为“点号路径 → 字符串值”。
     * 根节点为 List 时使用 items 前缀，便于和 CSV 的对象数组互转。
     */
    static Map<String, String> 扁平化(Object 数据) throws 转换异常 {
        if (数据 == null) {
            throw new 转换异常("Properties / INI 要求根节点是对象或数组，当前内容为空。");
        }
        if (!(数据 instanceof Map<?, ?>) && !(数据 instanceof List<?>)) {
            throw new 转换异常("Properties / INI 要求根节点是对象或数组；当前是标量，无法转换。");
        }
        Map<String, String> 结果 = new LinkedHashMap<>();
        if (数据 instanceof List<?>) {
            扁平化值(数据, "items", 结果);
        } else {
            扁平化值(数据, "", 结果);
        }
        return 结果;
    }

    private static void 扁平化值(Object 值, String 前缀, Map<String, String> 输出) {
        if (值 instanceof Map<?, ?> 映射) {
            if (映射.isEmpty()) {
                if (!前缀.isEmpty()) {
                    输出.put(前缀, "");
                }
                return;
            }
            for (Map.Entry<?, ?> 条目 : 映射.entrySet()) {
                String 键 = String.valueOf(条目.getKey());
                String 路径 = 前缀.isEmpty() ? 键 : 前缀 + "." + 键;
                扁平化值(条目.getValue(), 路径, 输出);
            }
            return;
        }
        if (值 instanceof List<?> 列表) {
            if (列表.isEmpty()) {
                if (!前缀.isEmpty()) {
                    输出.put(前缀, "");
                }
                return;
            }
            for (int 序号 = 0; 序号 < 列表.size(); 序号++) {
                String 路径 = 前缀.isEmpty() ? String.valueOf(序号) : 前缀 + "." + 序号;
                扁平化值(列表.get(序号), 路径, 输出);
            }
            return;
        }
        输出.put(前缀, 文本值(值));
    }

    /** 标量转 Properties/INI 字符串；null 写成空字符串。 */
    static String 文本值(Object 值) {
        if (值 == null) {
            return "";
        }
        if (值 instanceof String 文本) {
            return 文本;
        }
        if (值 instanceof BigDecimal 高精小数) {
            return 高精小数.toPlainString();
        }
        if (值 instanceof BigInteger 大整数) {
            return 大整数.toString();
        }
        if (值 instanceof Number || 值 instanceof Boolean || 值 instanceof Character) {
            return String.valueOf(值);
        }
        return String.valueOf(值);
    }

    /**
     * 把“点号路径 → 字符串”还原为嵌套 Map/List。
     * 冲突路径（同一名字既是标量又是对象）由后出现的值覆盖。
     */
    static Object 还原(Map<String, String> 扁平) {
        Map<String, Object> 根 = new LinkedHashMap<>();
        for (Map.Entry<String, String> 条目 : 扁平.entrySet()) {
            String 路径 = 条目.getKey();
            if (路径 == null || 路径.isEmpty()) {
                continue;
            }
            String[] 段 = 路径.split("\\.", -1);
            Map<String, Object> 当前 = 根;
            for (int i = 0; i < 段.length - 1; i++) {
                String 名 = 段[i];
                Object 已有 = 当前.get(名);
                if (!(已有 instanceof Map<?, ?>)) {
                    已有 = new LinkedHashMap<String, Object>();
                    当前.put(名, 已有);
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> 下一层 = (Map<String, Object>) 已有;
                当前 = 下一层;
            }
            当前.put(段[段.length - 1], 条目.getValue());
        }
        return 规范化(根);
    }

    /** 递归地把键恰好为连续 0..n-1 的 Map 转成 List。 */
    private static Object 规范化(Object 值) {
        if (!(值 instanceof Map<?, ?> 映射)) {
            return 值;
        }
        Map<String, Object> 已规范 = new LinkedHashMap<>();
        for (Map.Entry<?, ?> 条目 : 映射.entrySet()) {
            已规范.put(String.valueOf(条目.getKey()), 规范化(条目.getValue()));
        }
        if (已规范.isEmpty()) {
            return 已规范;
        }
        int 个数 = 已规范.size();
        boolean 可转列表 = true;
        for (int i = 0; i < 个数; i++) {
            if (!已规范.containsKey(String.valueOf(i))) {
                可转列表 = false;
                break;
            }
        }
        if (!可转列表) {
            return 已规范;
        }
        List<Object> 列表 = new ArrayList<>(个数);
        for (int i = 0; i < 个数; i++) {
            列表.add(已规范.get(String.valueOf(i)));
        }
        return 列表;
    }
}
