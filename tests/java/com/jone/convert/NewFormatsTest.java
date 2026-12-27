package com.jone.convert;

import com.jone.testutil.临时目录;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 新格式 TOML / XML / Properties / INI 的编解码与互转测试，
 * 以及转换前预览接口的表格、树形、计数与错误展示测试。
 */
@DisplayName("新增格式与预览")
class NewFormatsTest {

    private Path 工作目录;

    @BeforeEach
    void 准备目录() throws IOException {
        工作目录 = 临时目录.创建("新格式");
    }

    @AfterEach
    void 清理目录() {
        临时目录.删除(工作目录);
    }

    private Path 写入(String 文件名, String 内容) throws IOException {
        Path 文件 = 工作目录.resolve(文件名);
        Files.createDirectories(文件.getParent());
        Files.writeString(文件, 内容, StandardCharsets.UTF_8);
        return 文件;
    }

    private String 读取(Path 文件) throws IOException {
        return Files.readString(文件, StandardCharsets.UTF_8);
    }

    private String 转换(String 源文件, String 目标文件) {
        return ConversionService.转换(工作目录.resolve(源文件).toString(),
                工作目录.resolve(目标文件).toString(), true);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> 读JSON(Path 文件) throws Exception {
        return (Map<String, Object>) JsonCodec.解析(读取(文件));
    }

    // ------------------------------------------------------------------
    // TOML
    // ------------------------------------------------------------------

    @Test
    @DisplayName("JSON 嵌套对象可转 TOML 并转回 JSON")
    void JSON与TOML互转() throws Exception {
        String 源 = "{\"app\":{\"name\":\"Jone\",\"port\":8080},\"enabled\":true,\"tags\":[\"配置\",\"桌面\"]}";
        Path 输入 = 写入("配置.json", 源);

        String 错误 = 转换("配置.json", "配置.toml");

        assertEquals("", 错误, "JSON→TOML 应成功");
        String TOML = 读取(工作目录.resolve("配置.toml"));
        assertTrue(TOML.contains("[app]"), "应生成 app 表，实际：" + TOML);
        assertTrue(TOML.contains("8080"), "整数应保留");

        错误 = 转换("配置.toml", "回转.json");
        assertEquals("", 错误, "TOML→JSON 应成功");
        Map<String, Object> 数据 = 读JSON(工作目录.resolve("回转.json"));
        assertEquals("Jone", ((Map<?, ?>) 数据.get("app")).get("name"));
        assertEquals(8080L, ((Map<?, ?>) 数据.get("app")).get("port"));
        assertEquals(Boolean.TRUE, 数据.get("enabled"));
        assertEquals(List.of("配置", "桌面"), 数据.get("tags"));
        assertTrue(Files.exists(输入));
    }

    @Test
    @DisplayName("CSV 对象数组可转 TOML（items 数组表）并转回 CSV")
    void CSV与TOML互转() throws IOException {
        Path 输入 = 写入("学生.csv", "姓名,年龄\n张三,18\n李四,20\n");

        String 错误 = 转换("学生.csv", "学生.toml");

        assertEquals("", 错误, "CSV→TOML 应成功");
        String TOML = 读取(工作目录.resolve("学生.toml"));
        assertTrue(TOML.contains("[[items]]"), "应生成 items 数组表，实际：" + TOML);
        assertTrue(TOML.contains("张三"), "应保留中文内容：" + TOML);

        错误 = 转换("学生.toml", "回转学生.csv");
        assertEquals("", 错误, "TOML→CSV 应识别 items 包装并成功");
        String CSV = 读取(工作目录.resolve("回转学生.csv"));
        assertTrue(CSV.contains("姓名") && CSV.contains("张三"), "回转 CSV 内容：" + CSV);
    }

    @Test
    @DisplayName("非法 TOML 应返回中文错误")
    void 非法TOML() throws IOException {
        写入("坏.toml", "[app\nname = \"Jone\"");

        String 错误 = 转换("坏.toml", "坏.json");

        assertTrue(错误.contains("TOML 格式非法"), "实际：" + 错误);
        assertFalse(Files.exists(工作目录.resolve("坏.json")));
    }

    // ------------------------------------------------------------------
    // XML
    // ------------------------------------------------------------------

    @Test
    @DisplayName("JSON 可转带类型的 XML 并无损转回")
    void JSON与XML互转() throws Exception {
        String 源 = "{\"app\":{\"name\":\"Jone\",\"port\":8080,\"enabled\":true},\"tags\":[\"配置\",\"桌面\"],\"first name\":\"张三\",\"empty\":null}";
        Path 输入 = 写入("配置.json", 源);

        String 错误 = 转换("配置.json", "配置.xml");

        assertEquals("", 错误, "JSON→XML 应成功");
        String XML = 读取(工作目录.resolve("配置.xml"));
        assertTrue(XML.contains("<app"), "应生成 app 元素，实际：" + XML);
        assertTrue(XML.contains("type=\"array\""), "数组应带类型");
        assertTrue(XML.contains("key=\"first name\""), "非法 XML 名字的键应变成 entry/@key");

        错误 = 转换("配置.xml", "回转.json");
        assertEquals("", 错误, "XML→JSON 应成功");
        Map<String, Object> 数据 = 读JSON(工作目录.resolve("回转.json"));
        Map<?, ?> app = (Map<?, ?>) 数据.get("app");
        assertEquals("Jone", app.get("name"));
        assertEquals(8080L, app.get("port"));
        assertEquals(Boolean.TRUE, app.get("enabled"));
        assertEquals(List.of("配置", "桌面"), 数据.get("tags"));
        assertEquals("张三", 数据.get("first name"));
        assertTrue(数据.containsKey("empty") && 数据.get("empty") == null);
    }

    @Test
    @DisplayName("非法 XML 与带 DOCTYPE 的 XML 都应返回中文错误")
    void 非法XML() throws IOException {
        写入("坏.xml", "<root><a></root>");
        写入("危险.xml", "<!DOCTYPE root [<!ENTITY xxe \"x\">]><root>&xxe;</root>");

        String 错误 = 转换("坏.xml", "坏.json");
        assertTrue(错误.contains("XML"), "实际：" + 错误);

        String 危险错误 = 转换("危险.xml", "危险.json");
        assertTrue(危险错误.contains("XML"), "DOCTYPE 应被拒绝，实际：" + 危险错误);
    }

    // ------------------------------------------------------------------
    // Properties / INI
    // ------------------------------------------------------------------

    @Test
    @DisplayName("嵌套 JSON 可转 Properties 并还原点号结构（值保持字符串）")
    void JSON与Properties互转() throws Exception {
        写入("配置.json", "{\"server\":{\"host\":\"localhost\",\"port\":8080},\"name\":\"测试 应用\",\"note\":\" leading\"}");

        String 错误 = 转换("配置.json", "配置.properties");

        assertEquals("", 错误, "JSON→Properties 应成功");
        String 文本 = 读取(工作目录.resolve("配置.properties"));
        assertTrue(文本.contains("server.host = localhost"), "实际：" + 文本);
        assertTrue(文本.contains("name = 测试 应用"), "中文和值中的空格应保留：" + 文本);

        错误 = 转换("配置.properties", "回转.json");
        assertEquals("", 错误, "Properties→JSON 应成功");
        Map<String, Object> 数据 = 读JSON(工作目录.resolve("回转.json"));
        assertEquals("localhost", ((Map<?, ?>) 数据.get("server")).get("host"));
        assertEquals("8080", ((Map<?, ?>) 数据.get("server")).get("port"));
        assertEquals("测试 应用", 数据.get("name"));
        assertEquals(" leading", 数据.get("note"), "开头的空格应经转义保留");
    }

    @Test
    @DisplayName("INI 支持节、注释、嵌套键与数组回转")
    void INI互转() throws Exception {
        写入("配置.ini", "; 注释\nname = Jone\n[server]\nhost = localhost\nport = 8080\n[items]\n0.name = 张三\n1.name = 李四\n");

        String 错误 = 转换("配置.ini", "配置.json");

        assertEquals("", 错误, "INI→JSON 应成功");
        Map<String, Object> 数据 = 读JSON(工作目录.resolve("配置.json"));
        assertEquals("Jone", 数据.get("name"));
        assertEquals("localhost", ((Map<?, ?>) 数据.get("server")).get("host"));
        List<?> items = (List<?>) 数据.get("items");
        assertEquals(2, items.size());
        assertEquals("张三", ((Map<?, ?>) items.get(0)).get("name"));

        错误 = 转换("配置.json", "回转.ini");
        assertEquals("", 错误, "JSON→INI 应成功");
        String 文本 = 读取(工作目录.resolve("回转.ini"));
        assertTrue(文本.contains("[server]"), "实际：" + 文本);
        assertTrue(文本.contains("host = localhost"), "实际：" + 文本);

        错误 = 转换("回转.ini", "再回转.json");
        assertEquals("", 错误);
        Map<String, Object> 再次 = 读JSON(工作目录.resolve("再回转.json"));
        assertEquals("Jone", 再次.get("name"));
        assertEquals("localhost", ((Map<?, ?>) 再次.get("server")).get("host"));
    }

    @Test
    @DisplayName("CSV 可经 INI 的 [items] 节回转 CSV")
    void CSV与INI互转() throws IOException {
        写入("学生.csv", "姓名,年龄\n张三,18\n李四,20\n");

        assertEquals("", 转换("学生.csv", "学生.ini"));
        String INI = 读取(工作目录.resolve("学生.ini"));
        assertTrue(INI.contains("[items]"), "CSV 根数组应进入 [items] 节，实际：" + INI);
        assertEquals("", 转换("学生.ini", "回转学生.csv"));
        String CSV = 读取(工作目录.resolve("回转学生.csv"));
        assertTrue(CSV.contains("姓名") && CSV.contains("张三") && CSV.contains("李四"));
    }

    @Test
    @DisplayName("非法 INI 应带行号返回中文错误")
    void 非法INI() throws IOException {
        写入("坏.ini", "[server]\n这一行没有等号\n");

        String 错误 = 转换("坏.ini", "坏.json");

        assertTrue(错误.contains("INI 格式非法") && 错误.contains("第 2 行"), "实际：" + 错误);
    }

    // ------------------------------------------------------------------
    // 预览
    // ------------------------------------------------------------------

    @Test
    @DisplayName("CSV 预览应包含解析摘要、表格与树形两套文本")
    void CSV预览() throws IOException {
        Path 文件 = 写入("学生.csv", "姓名,年龄\n张三,18\n李四,20\n");

        String[] 预览 = ConversionService.生成预览(文件.toString());

        assertEquals("", 预览[0], "有效 CSV 不应报错");
        assertTrue(预览[1].contains("表格 2 行 × 2 列"), "摘要应包含行列数，实际：" + 预览[1]);
        assertTrue(预览[1].contains("树形") && 预览[1].contains("节点") && 预览[1].contains("深度"));
        assertTrue(预览[2].contains("姓名") && 预览[2].contains("张三"), "表格文本：" + 预览[2]);
        assertTrue(预览[3].contains("对象") && 预览[3].contains("姓名"), "树形文本：" + 预览[3]);
        assertFalse(Files.exists(工作目录.resolve("学生.json")), "预览本身不应写输出文件");
    }

    @Test
    @DisplayName("预览解析错误时返回中文错误且不产生输出文本")
    void 预览解析错误() throws IOException {
        Path 文件 = 写入("坏.json", "{\"a\": [1, 2, }");

        String[] 预览 = ConversionService.生成预览(文件.toString());

        assertTrue(预览[0].contains("JSON 格式非法"), "实际：" + 预览[0]);
        assertEquals("", 预览[1]);
        assertEquals("", 预览[2]);
        assertEquals("", 预览[3]);
    }

    @Test
    @DisplayName("对象与嵌套数组预览应显示正确的顶层摘要和树形节点")
    void 对象预览() throws IOException {
        Path 文件 = 写入("配置.json", "{\"应用\":{\"主题\":\"深色\",\"宽度\":1200},\"版本\":2}");

        String[] 预览 = ConversionService.生成预览(文件.toString());

        assertEquals("", 预览[0]);
        assertTrue(预览[1].contains("表格 2 行 × 2 列"), "对象顶层按键/值表显示，实际：" + 预览[1]);
        assertTrue(预览[2].contains("应用"), "表格应包含顶层字段");
        assertTrue(预览[3].contains("对象") && 预览[3].contains("主题"), "树形应包含嵌套字段：" + 预览[3]);
    }

    @Test
    @DisplayName("不存在的文件预览应返回中文错误")
    void 预览文件不存在() {
        String[] 预览 = ConversionService.生成预览(工作目录.resolve("没有.json").toString());

        assertTrue(预览[0].contains("源文件不存在"), "实际：" + 预览[0]);
    }
}
