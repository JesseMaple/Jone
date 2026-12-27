package com.jone;

import com.jone.convert.ConversionService;
import com.jone.convert.FormatCatalog;
import com.jone.testutil.临时目录;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 命令行模式 CliMain 的单元测试：不启动 JavaFX，直接调用可测试入口并捕获输出。
 */
@DisplayName("命令行模式 CliMain")
class CliMainTest {

    private Path 工作目录;

    @BeforeEach
    void 准备目录() throws IOException {
        工作目录 = 临时目录.创建("CLI命令行");
    }

    @AfterEach
    void 清理目录() {
        临时目录.删除(工作目录);
    }

    private Path 写入(String 文件名, String 内容) throws IOException {
        Path 文件 = 工作目录.resolve(文件名);
        Files.createDirectories(文件.toAbsolutePath().getParent());
        Files.writeString(文件, 内容, StandardCharsets.UTF_8);
        return 文件;
    }

    private String 读取(Path 文件) throws IOException {
        return Files.readString(文件, StandardCharsets.UTF_8);
    }

    /** 捕获 stdout/stderr 与退出码。 */
    private static final class 结果 {
        final int 退出码;
        final String 输出;
        final String 错误;

        结果(int 退出码, String 输出, String 错误) {
            this.退出码 = 退出码;
            this.输出 = 输出;
            this.错误 = 错误;
        }
    }

    private 结果 执行(String... 参数) {
        ByteArrayOutputStream 输出流 = new ByteArrayOutputStream();
        ByteArrayOutputStream 错误流 = new ByteArrayOutputStream();
        try (PrintStream 输出 = new PrintStream(输出流, true, StandardCharsets.UTF_8);
             PrintStream 错误 = new PrintStream(错误流, true, StandardCharsets.UTF_8)) {
            int 退出码 = CliMain.运行(参数, 输出, 错误);
            return new 结果(退出码, 输出流.toString(StandardCharsets.UTF_8), 错误流.toString(StandardCharsets.UTF_8));
        }
    }

    @Test
    @DisplayName("无参数与 help 应打印用法并返回 0")
    void 帮助与无参数() {
        结果 无参数 = 执行();
        assertEquals(0, 无参数.退出码);
        assertTrue(无参数.输出.contains("Jone 命令行模式"));
        assertTrue(无参数.输出.contains("jone convert"));

        结果 帮助 = 执行("help");
        assertEquals(0, 帮助.退出码);
        assertTrue(帮助.输出.contains("--overwrite"));
    }

    @Test
    @DisplayName("formats 应列出全部七种格式")
    void 列出格式() {
        结果 结果 = 执行("formats");

        assertEquals(0, 结果.退出码);
        for (String 格式 : FormatCatalog.全部格式()) {
            assertTrue(结果.输出.contains(格式), "缺少格式 " + 格式 + "，实际：" + 结果.输出);
        }
        assertTrue(结果.输出.contains("*.toml"));
        assertTrue(结果.输出.contains("*.properties"));
    }

    @Test
    @DisplayName("未知命令、缺少目标格式、未知选项应返回参数错误码 2")
    void 参数错误() {
        结果 未知命令 = 执行("nope");
        assertEquals(2, 未知命令.退出码);
        assertTrue(未知命令.错误.contains("未知命令"));

        结果 缺少目标 = 执行("convert", 工作目录.resolve("a.csv").toString());
        assertEquals(2, 缺少目标.退出码);
        assertTrue(缺少目标.错误.contains("缺少目标格式"));

        结果 未知格式 = 执行("convert", 工作目录.resolve("a.csv").toString(), "--to", "HOCON");
        assertEquals(2, 未知格式.退出码);
        assertTrue(未知格式.错误.contains("不支持的目标格式"));

        结果 未知选项 = 执行("convert", "a.csv", "--to", "json", "--bogus");
        assertEquals(2, 未知选项.退出码);
        assertTrue(未知选项.错误.contains("未知选项"));
    }

    @Test
    @DisplayName("convert 应按默认规则输出到源文件同目录，并可指定 --output")
    void 基本转换() throws IOException {
        Path 输入 = 写入("学生.csv", "姓名,年龄\n张三,18\n");

        结果 默认 = 执行("convert", 输入.toString(), "--to", "json");
        assertEquals(0, 默认.退出码, "错误：" + 默认.错误);
        assertTrue(默认.输出.contains("成功："), 默认.输出);
        Path 默认输出 = 工作目录.resolve("学生.json");
        assertTrue(Files.exists(默认输出));
        assertTrue(读取(默认输出).contains("张三"));

        Path 指定输出 = 工作目录.resolve("输出").resolve("结果.toml");
        结果 指定 = 执行("convert", 输入.toString(), "--to", "TOML", "--output", 指定输出.toString());
        assertEquals(0, 指定.退出码, "错误：" + 指定.错误);
        assertTrue(Files.exists(指定输出));
        assertTrue(读取(指定输出).contains("[[items]]"));
    }

    @Test
    @DisplayName("默认不覆盖会加序号；--overwrite 会备份，随后 undo 可恢复")
    void 覆盖保护与撤销() throws IOException {
        Path 输入 = 写入("配置.csv", "a,b\n1,2\n");
        Path 目标 = 写入("配置.json", "旧内容");

        结果 不覆盖 = 执行("convert", 输入.toString(), "--to", "json");
        assertEquals(0, 不覆盖.退出码);
        assertEquals("旧内容", 读取(目标), "默认不覆盖应保留旧目标");
        assertTrue(Files.exists(工作目录.resolve("配置_1.json")));

        结果 覆盖 = 执行("convert", 输入.toString(), "--to", "json", "--overwrite");
        assertEquals(0, 覆盖.退出码, "错误：" + 覆盖.错误);
        assertTrue(覆盖.输出.contains("备份："), 覆盖.输出);
        assertTrue(ConversionService.存在备份(目标.toString()));
        assertTrue(读取(目标).contains("\"a\": \"1\""));

        结果 撤销 = 执行("undo", 目标.toString());
        assertEquals(0, 撤销.退出码, "错误：" + 撤销.错误);
        assertEquals("旧内容", 读取(目标), "undo 后应恢复旧内容");
        assertFalse(ConversionService.存在备份(目标.toString()));

        结果 再次撤销 = 执行("undo", 目标.toString());
        assertEquals(1, 再次撤销.退出码);
        assertTrue(再次撤销.错误.contains("没有可撤销的备份"));
    }

    @Test
    @DisplayName("文件夹输入应递归转换；批量模式禁止 --output")
    void 批量与文件夹() throws IOException {
        写入("甲.csv", "姓名\n张三\n");
        写入("子目录/乙.csv", "姓名\n李四\n");
        写入("子目录/说明.txt", "不是转换格式");

        结果 转换目录 = 执行("convert", 工作目录.toString(), "--to", "json");
        assertEquals(0, 转换目录.退出码, "错误：" + 转换目录.错误);
        assertTrue(转换目录.输出.contains("成功："));
        assertTrue(转换目录.输出.contains("成功 2"));
        assertTrue(Files.exists(工作目录.resolve("甲.json")));
        assertTrue(Files.exists(工作目录.resolve("子目录").resolve("乙.json")));

        结果 批量指定输出 = 执行("convert", 工作目录.toString(), "--to", "json",
                "--output", 工作目录.resolve("某个.json").toString());
        assertEquals(2, 批量指定输出.退出码);
        assertTrue(批量指定输出.错误.contains("--output"));
    }

    @Test
    @DisplayName("源格式与目标格式相同时应跳过，不算失败")
    void 同格式跳过() throws IOException {
        Path 输入 = 写入("数据.json", "[{\"a\":1}]");

        结果 结果 = 执行("convert", 输入.toString(), "--to", "JSON");

        assertEquals(0, 结果.退出码);
        assertTrue(结果.输出.contains("跳过："));
        assertTrue(结果.输出.contains("失败 0"));
    }

    @Test
    @DisplayName("preview 应输出摘要和表格；--tree 输出树形；坏文件返回 1")
    void 预览命令() throws IOException {
        Path 输入 = 写入("学生.csv", "姓名,年龄\n张三,18\n");

        结果 表格 = 执行("preview", 输入.toString());
        assertEquals(0, 表格.退出码, "错误：" + 表格.错误);
        assertTrue(表格.输出.contains("表格 1 行 × 2 列"));
        assertTrue(表格.输出.contains("姓名"));
        assertTrue(表格.输出.contains("张三"));

        结果 树形 = 执行("preview", 输入.toString(), "--tree");
        assertEquals(0, 树形.退出码);
        assertTrue(树形.输出.contains("对象"));
        assertTrue(树形.输出.contains("姓名"));

        Path 坏 = 写入("坏.json", "{\"a\": ");
        结果 错误 = 执行("preview", 坏.toString());
        assertEquals(1, 错误.退出码);
        assertTrue(错误.错误.contains("JSON 格式非法"), "实际：" + 错误.错误);
    }

    @Test
    @DisplayName("不存在的输入应返回 1 且不产生输出")
    void 输入不存在() {
        Path 不存在 = 工作目录.resolve("没有.csv");

        结果 结果 = 执行("convert", 不存在.toString(), "--to", "json");

        assertEquals(1, 结果.退出码);
        assertTrue(结果.错误.contains("输入不存在"));
    }
}
