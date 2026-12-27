package com.jone;

import javafx.application.Application;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * 打包版启动入口（供 jpackage、可执行 GUI jar 使用）。
 *
 * 普通开发运行（mvn javafx:run）仍走 App.main，配置继续放项目根目录。
 * 打包版由 jpackage 设置 jpackage.app-path 系统属性：
 * - 若程序目录可写（便携版），配置、临时文件、JavaFX/JNA 缓存全部放程序目录的 data/；
 * - 若程序目录不可写（安装到 Program Files），则放 %LOCALAPPDATA%\Jone。
 *
 * 在启动 JavaFX 之前设置这些属性，避免 JavaFX/JNA 把原生库解压到 C 盘用户目录。
 */
public final class Launcher {

    private Launcher() {
        throw new UnsupportedOperationException("工具类禁止实例化");
    }

    public static void main(String[] 参数) {
        配置打包数据目录();
        Application.launch(App.class, 参数);
    }

    private static void 配置打包数据目录() {
        if (非空(System.getProperty("jone.dataDir"))) {
            return; // 已经由外部显式指定
        }
        String 应用路径 = System.getProperty("jpackage.app-path");
        if (!非空(应用路径)) {
            return; // 不是 jpackage 启动：保留开发期行为（config.json 放当前目录）
        }
        Path 应用目录;
        try {
            应用目录 = Path.of(应用路径).toAbsolutePath().getParent();
        } catch (InvalidPathException 异常) {
            return;
        }
        if (应用目录 == null) {
            return;
        }

        Path 数据目录;
        Path 便携数据 = 应用目录.resolve("data");
        if (目录可写(便携数据)) {
            数据目录 = 便携数据;
        } else {
            String 本地应用数据 = System.getenv("LOCALAPPDATA");
            Path 基础;
            if (非空(本地应用数据)) {
                基础 = Path.of(本地应用数据);
            } else {
                String 用户目录 = System.getProperty("user.home", ".");
                基础 = Path.of(用户目录, "AppData", "Local");
            }
            数据目录 = 基础.resolve("Jone");
            try {
                Files.createDirectories(数据目录);
            } catch (IOException | SecurityException 异常) {
                return;
            }
        }

        try {
            Files.createDirectories(数据目录);
            Path 临时目录 = Files.createDirectories(数据目录.resolve("tmp"));
            Path 缓存目录 = Files.createDirectories(数据目录.resolve("cache"));
            System.setProperty("jone.dataDir", 数据目录.toString());
            System.setProperty("jone.diagnosticDir", 数据目录.toString());
            System.setProperty("java.io.tmpdir", 临时目录.toString());
            System.setProperty("jna.tmpdir", 临时目录.toString());
            System.setProperty("javafx.cachedir", 缓存目录.toString());
        } catch (IOException | SecurityException 异常) {
            // 数据目录不可用时不强行覆盖属性，应用会在当前目录按原行为启动
        }
    }

    private static boolean 目录可写(Path 目录) {
        try {
            Files.createDirectories(目录);
            Path 探针 = 目录.resolve(".jone-write-probe-" + System.nanoTime() + ".tmp");
            Files.writeString(探针, "probe");
            Files.deleteIfExists(探针);
            return true;
        } catch (IOException | RuntimeException 异常) {
            return false;
        }
    }

    private static boolean 非空(String 文本) {
        return 文本 != null && !文本.isBlank();
    }
}
