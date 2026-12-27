package com.jone.ui;

import com.jone.config.ConfigStore;
import com.jone.convert.ConversionService;
import com.jone.convert.FormatCatalog;
import com.jone.theme.ThemeEngine;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.event.EventHandler;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.effect.InnerShadow;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 格式转换页：源格式 / 目标格式选择、文件选择、确认与取消、覆盖确认弹窗。
 *
 * 关键约定（PRD 第三章第五节）：
 * - 左右格式不能相同，选择列表里会屏蔽对方的格式；
 * - 选择文件时按当前源格式过滤后缀；
 * - 「确认」未选文件时深灰禁用，选中文件后变主题色，尺寸 50×30、圆角 15px；
 * - 「取消」始终淡灰，点击清除已选文件；两按钮间距 40px；
 * - 点确认先弹无边框模态窗询问是否覆盖，选「否」时同名文件自动加序号。
 *
 * 支持批量队列、文件夹拖入、源格式自动识别，以及覆盖前备份和撤销。
 */
public final class 转换页 extends VBox {

    private final Stage 舞台;
    private final String 配置路径;
    private final String 主题色;
    private final String 强调色;
    private final String 文字色;
    private final String 卡片色;
    private final Runnable 返回主页回调;
    private final EventHandler<KeyEvent> 返回快捷键;

    private String 源格式;
    private String 目标格式;
    private final List<String> 已选文件列表 = new ArrayList<>();
    private final List<String> 可撤销目标 = new ArrayList<>();

    private Button 源格式按钮;
    private Button 目标格式按钮;
    private Button 选择文件按钮;
    private Button 选择文件夹按钮;
    private Button 确认按钮;
    private Button 取消按钮;
    private Button 撤销按钮;
    private ListView<String> 队列列表;
    private VBox 预览面板;
    private Label 预览摘要;
    private TextArea 预览文本;
    private ToggleButton 表格模式按钮;
    private ToggleButton 树形模式按钮;
    private String 预览错误 = "";
    private String 表格预览文本 = "";
    private String 树形预览文本 = "";
    private Label 文件提示;
    private Label 状态提示;

    /**
     * @param 舞台     主窗口（文件选择器与弹窗的宿主）
     * @param 配置路径 config.json 路径
     * @param 主题色   当前主题色
     * @param 强调色   强调色
     * @param 文字色   正文文字色
     */
    public 转换页(Stage 舞台, String 配置路径, String 主题色, String 强调色, String 文字色) {
        this(舞台, 配置路径, 主题色, 强调色, 文字色, null);
    }

    /**
     * @param 返回主页回调 点击「返回主页」或按 Esc 时调用；null 时按钮不做任何事
     */
    public 转换页(Stage 舞台, String 配置路径, String 主题色, String 强调色, String 文字色,
                  Runnable 返回主页回调) {
        this.舞台 = 舞台;
        this.配置路径 = 配置路径;
        this.主题色 = 主题色;
        this.强调色 = 强调色;
        this.文字色 = 文字色;
        this.卡片色 = ThemeEngine.混白(主题色, 0.975);
        this.返回主页回调 = 返回主页回调;
        this.返回快捷键 = 事件 -> {
            if (事件.getCode() == KeyCode.ESCAPE && this.返回主页回调 != null) {
                this.返回主页回调.run();
                事件.consume();
            }
        };

        读取格式配置();

        setAlignment(Pos.CENTER);
        setSpacing(12);
        setStyle("-fx-background-color: transparent;");

        构建界面();
        刷新按钮状态();
        启用拖放();
        sceneProperty().addListener((观察者, 旧场景, 新场景) -> {
            if (旧场景 != null) {
                旧场景.removeEventFilter(KeyEvent.KEY_PRESSED, 返回快捷键);
            }
            if (新场景 != null) {
                新场景.addEventFilter(KeyEvent.KEY_PRESSED, 返回快捷键);
            }
        });
    }

    // ------------------------------------------------------------------
    // 界面构建
    // ------------------------------------------------------------------

    private void 构建界面() {
        Button 返回按钮 = new Button("← 返回主页");
        返回按钮.setId("返回主页按钮");
        返回按钮.setCursor(Cursor.HAND);
        返回按钮.setStyle("-fx-background-color: transparent; -fx-background-radius: 8;"
                + "-fx-text-fill: " + 强调色 + "; -fx-font-size: 13px; -fx-padding: 4 8 4 8;");
        返回按钮.setOnAction(事件 -> {
            if (返回主页回调 != null) {
                返回主页回调.run();
            }
        });
        HBox 顶部行 = new HBox(返回按钮);
        顶部行.setAlignment(Pos.CENTER_LEFT);
        顶部行.setMaxWidth(760);

        Label 源标签 = 小型标签("源格式");
        Label 目标标签 = 小型标签("目标格式");
        Label 箭头 = 小型标签("→");

        源格式按钮 = 创建格式按钮(() -> 弹出格式菜单(true));
        目标格式按钮 = 创建格式按钮(() -> 弹出格式菜单(false));
        选择文件按钮 = 创建选择文件按钮();
        选择文件夹按钮 = 创建选择文件夹按钮();

        HBox 控制行 = new HBox(12, 源标签, 源格式按钮, 箭头, 目标标签, 目标格式按钮,
                选择文件按钮, 选择文件夹按钮);
        控制行.setAlignment(Pos.CENTER);

        文件提示 = new Label("尚未选择文件（也可以把文件或文件夹拖到这里）");
        文件提示.setWrapText(true);
        文件提示.setMaxWidth(760);
        文件提示.setStyle("-fx-text-fill: " + 文字色 + "; -fx-font-size: 12px; -fx-opacity: 0.75;");

        队列列表 = new ListView<>();
        队列列表.setId("批量队列");
        队列列表.setPrefHeight(96);
        队列列表.setMaxHeight(120);
        队列列表.setMaxWidth(720);
        队列列表.setFocusTraversable(false);
        队列列表.setStyle("-fx-control-inner-background: " + 卡片色 + ";"
                + "-fx-background-color: transparent;"
                + "-fx-border-color: " + ThemeEngine.侧边栏边框色() + ";"
                + "-fx-border-radius: 10; -fx-background-radius: 10;"
                + "-fx-text-fill: " + 文字色 + "; -fx-font-size: 12px;");
        队列列表.setVisible(false);
        队列列表.setManaged(false);

        预览面板 = 构建预览面板();

        确认按钮 = 创建操作按钮("确认", true);
        取消按钮 = 创建操作按钮("取消", false);
        HBox 按钮行 = new HBox(40, 确认按钮, 取消按钮);
        按钮行.setAlignment(Pos.CENTER);

        撤销按钮 = 创建撤销按钮();
        HBox 撤销行 = new HBox(撤销按钮);
        撤销行.setAlignment(Pos.CENTER);

        状态提示 = new Label(" ");
        状态提示.setWrapText(true);
        状态提示.setMaxWidth(760);
        状态提示.setStyle("-fx-text-fill: " + 强调色 + "; -fx-font-size: 12px;");

        getChildren().addAll(顶部行, 控制行, 文件提示, 队列列表, 预览面板, 按钮行, 撤销行, 状态提示);
    }

    /** 构建只看不写的结构化预览面板：摘要 + 表格/树形切换 + 等宽文本框。 */
    private VBox 构建预览面板() {
        Label 标题 = new Label("转换前预览（只读，尚未写入）");
        标题.setStyle("-fx-text-fill: " + 文字色 + "; -fx-font-size: 12px; -fx-font-weight: bold;");

        ToggleGroup 组 = new ToggleGroup();
        表格模式按钮 = 创建预览切换按钮("表格", 组, true);
        树形模式按钮 = 创建预览切换按钮("树形", 组, false);
        表格模式按钮.setId("预览-表格");
        树形模式按钮.setId("预览-树形");
        表格模式按钮.setOnAction(事件 -> 切换预览模式(true));
        树形模式按钮.setOnAction(事件 -> 切换预览模式(false));

        HBox 切换行 = new HBox(8, 标题, 表格模式按钮, 树形模式按钮);
        切换行.setAlignment(Pos.CENTER_LEFT);
        切换行.setMaxWidth(720);

        预览摘要 = new Label(" ");
        预览摘要.setWrapText(true);
        预览摘要.setMaxWidth(720);
        预览摘要.setStyle("-fx-text-fill: " + 文字色 + "; -fx-font-size: 12px;");

        预览文本 = new TextArea();
        预览文本.setId("预览文本");
        预览文本.setEditable(false);
        预览文本.setWrapText(false);
        预览文本.setPrefHeight(150);
        预览文本.setMaxWidth(720);
        预览文本.setStyle("-fx-control-inner-background: " + 卡片色 + ";"
                + "-fx-background-color: " + 卡片色 + ";"
                + "-fx-text-fill: " + 文字色 + ";"
                + "-fx-border-color: " + ThemeEngine.侧边栏边框色() + ";"
                + "-fx-border-radius: 8; -fx-background-radius: 8;"
                + "-fx-font-family: 'Consolas', 'Cascadia Mono', 'Microsoft YaHei UI';"
                + "-fx-font-size: 12px;");

        VBox 面板 = new VBox(6, 切换行, 预览摘要, 预览文本);
        面板.setAlignment(Pos.CENTER);
        面板.setFillWidth(false);
        面板.setVisible(false);
        面板.setManaged(false);
        return 面板;
    }

    private ToggleButton 创建预览切换按钮(String 文本, ToggleGroup 组, boolean 默认选中) {
        ToggleButton 按钮 = new ToggleButton(文本);
        按钮.setToggleGroup(组);
        按钮.setSelected(默认选中);
        按钮.setCursor(Cursor.HAND);
        按钮.setStyle(预览切换样式(默认选中));
        return 按钮;
    }

    private String 预览切换样式(boolean 选中) {
        String 字色 = 选中
                ? (ThemeEngine.是亮色(强调色) ? "#1F2430" : "#FFFFFF")
                : 文字色;
        return "-fx-background-color: " + (选中 ? 强调色 : "transparent") + ";"
                + "-fx-background-radius: 8;"
                + "-fx-border-color: " + ThemeEngine.侧边栏边框色() + ";"
                + "-fx-border-radius: 8;"
                + "-fx-text-fill: " + 字色 + ";"
                + "-fx-font-size: 12px; -fx-padding: 4 10 4 10;";
    }

    private Label 小型标签(String 文本) {
        Label 标签 = new Label(文本);
        标签.setStyle("-fx-text-fill: " + 文字色 + "; -fx-font-size: 13px;");
        return 标签;
    }

    /** 凹陷视觉的无边框格式选择按钮 */
    private Button 创建格式按钮(Runnable 点击行为) {
        Button 按钮 = new Button("CSV");
        按钮.setCursor(Cursor.HAND);
        按钮.setMinWidth(96);
        按钮.setStyle("-fx-background-color: " + 卡片色 + ";"
                + "-fx-background-radius: 8;"
                + "-fx-border-color: " + ThemeEngine.侧边栏边框色() + ";"
                + "-fx-border-radius: 8;"
                + "-fx-text-fill: " + 文字色 + ";"
                + "-fx-font-size: 13px;"
                + "-fx-padding: 6 16 6 16;");

        // 内阴影模拟「凹陷」质感
        InnerShadow 凹陷 = new InnerShadow();
        凹陷.setColor(Color.web("#000000", 0.20));
        凹陷.setRadius(5);
        凹陷.setOffsetY(1);
        按钮.setEffect(凹陷);

        按钮.setOnAction(事件 -> 点击行为.run());
        return 按钮;
    }

    private Button 创建选择文件按钮() {
        Button 按钮 = new Button("选择文件");
        按钮.setCursor(Cursor.HAND);
        按钮.setStyle("-fx-background-color: " + ThemeEngine.选中背景色(主题色, false) + ";"
                + "-fx-background-radius: 8;"
                + "-fx-text-fill: " + ThemeEngine.选中文字色(主题色, false) + ";"
                + "-fx-font-size: 13px;"
                + "-fx-padding: 6 16 6 16;");
        按钮.setOnAction(事件 -> 选择文件());
        return 按钮;
    }

    private Button 创建选择文件夹按钮() {
        Button 按钮 = new Button("选择文件夹");
        按钮.setCursor(Cursor.HAND);
        按钮.setStyle("-fx-background-color: " + ThemeEngine.选中背景色(主题色, false) + ";"
                + "-fx-background-radius: 8;"
                + "-fx-text-fill: " + ThemeEngine.选中文字色(主题色, false) + ";"
                + "-fx-font-size: 13px;"
                + "-fx-padding: 6 16 6 16;");
        按钮.setOnAction(事件 -> 选择文件夹());
        return 按钮;
    }

    /** 操作按钮：确认 / 取消，尺寸 50×30、圆角 15px */
    private Button 创建操作按钮(String 文本, boolean 是确认) {
        Button 按钮 = new Button(文本);
        按钮.setCursor(Cursor.HAND);
        按钮.setPrefSize(50, 30);
        按钮.setMinSize(50, 30);
        按钮.setMaxSize(50, 30);
        按钮.setStyle(操作按钮样式(是确认, false));
        if (是确认) {
            按钮.setOnAction(事件 -> 执行转换());
        } else {
            按钮.setOnAction(事件 -> 清除已选文件());
        }
        return 按钮;
    }

    private Button 创建撤销按钮() {
        Button 按钮 = new Button("撤销覆盖");
        按钮.setId("撤销覆盖按钮");
        按钮.setCursor(Cursor.HAND);
        按钮.setStyle("-fx-background-color: transparent; -fx-background-radius: 15;"
                + "-fx-border-color: " + 强调色 + "; -fx-border-radius: 15;"
                + "-fx-text-fill: " + 强调色 + "; -fx-font-size: 12px; -fx-padding: 5 14 5 14;");
        按钮.setOnAction(事件 -> 撤销覆盖并显示());
        按钮.setVisible(false);
        按钮.setManaged(false);
        return 按钮;
    }

    private String 操作按钮样式(boolean 是确认, boolean 可用) {
        if (!是确认) {
            // 取消：始终淡灰
            return "-fx-background-color: #E9ECF1; -fx-background-radius: 15;"
                    + "-fx-text-fill: #6B7280; -fx-font-size: 12px;";
        }
        if (!可用) {
            // 未选文件：深灰禁用
            return "-fx-background-color: #B9BEC7; -fx-background-radius: 15;"
                    + "-fx-text-fill: #F6F7F9; -fx-font-size: 12px;";
        }
        String 字色 = ThemeEngine.是亮色(强调色) ? "#1F2430" : "#FFFFFF";
        return "-fx-background-color: " + 强调色 + "; -fx-background-radius: 15;"
                + "-fx-text-fill: " + 字色 + "; -fx-font-size: 12px; -fx-font-weight: bold;";
    }

    // ------------------------------------------------------------------
    // 格式选择
    // ------------------------------------------------------------------

    private void 读取格式配置() {
        源格式 = FormatCatalog.标准格式名(ConfigStore.读取(配置路径, "converter.sourceFormat", "CSV"));
        目标格式 = FormatCatalog.标准格式名(ConfigStore.读取(配置路径, "converter.targetFormat", "JSON"));
        if (源格式.isEmpty()) {
            源格式 = FormatCatalog.CSV;
        }
        if (目标格式.isEmpty() || 目标格式.equals(源格式)) {
            目标格式 = 第一个不同格式(源格式);
        }
    }

    /** 弹出一个只包含「允许的格式」的菜单 */
    private void 弹出格式菜单(boolean 是源格式) {
        String 当前 = 是源格式 ? 源格式 : 目标格式;
        String 对方 = 是源格式 ? 目标格式 : 源格式;

        ContextMenu 菜单 = new ContextMenu();
        菜单.setStyle("-fx-background-color: " + 卡片色 + "; -fx-background-radius: 8;");
        for (String 格式 : FormatCatalog.全部格式()) {
            if (格式.equals(对方)) {
                continue; // 左右格式不能相同
            }
            MenuItem 项 = new MenuItem(格式 + (格式.equals(当前) ? "  ✓" : ""));
            项.setOnAction(事件 -> 设置格式(是源格式, 格式));
            菜单.getItems().add(项);
        }
        Button 触发按钮 = 是源格式 ? 源格式按钮 : 目标格式按钮;
        菜单.show(触发按钮, Side.BOTTOM, 0, 4);
    }

    private void 保存格式配置() {
        ConfigStore.写入(配置路径, "converter.sourceFormat", 源格式);
        ConfigStore.写入(配置路径, "converter.targetFormat", 目标格式);
    }

    /**
     * 设置某一侧的格式（供菜单点击与自动化自检使用）。
     * 左右格式不能相同：如果选中的格式与另一侧重复，会把另一侧自动换成一个不同格式。
     *
     * @param 是源格式 true 表示设置源格式，false 表示设置目标格式
     * @param 格式     格式标识（CSV / JSON / YAML）
     */
    public void 设置格式(boolean 是源格式, String 格式) {
        String 标准 = FormatCatalog.标准格式名(格式);
        if (标准.isEmpty()) {
            return;
        }
        if (是源格式) {
            if (标准.equals(目标格式)) {
                目标格式 = 第一个不同格式(标准);
            }
            源格式 = 标准;
        } else {
            if (标准.equals(源格式)) {
                源格式 = 第一个不同格式(标准);
            }
            目标格式 = 标准;
        }
        // 先落盘，再刷新界面
        保存格式配置();
        刷新按钮状态();
        刷新文件提示();
    }

    /** 当前源格式标识 */
    public String 当前源格式() {
        return 源格式;
    }

    /** 当前目标格式标识 */
    public String 当前目标格式() {
        return 目标格式;
    }

    private void 刷新格式按钮() {
        源格式按钮.setText(源格式 + "  ▾");
        目标格式按钮.setText(目标格式 + "  ▾");
    }

    /** 取一个与指定格式不同的格式 */
    private String 第一个不同格式(String 排除格式) {
        for (String 格式 : FormatCatalog.全部格式()) {
            if (!格式.equals(排除格式)) {
                return 格式;
            }
        }
        return 排除格式;
    }

    // ------------------------------------------------------------------
    // 文件选择
    // ------------------------------------------------------------------

    /** 支持把文件或文件夹从资源管理器拖进转换页。 */
    private void 启用拖放() {
        setOnDragOver(事件 -> {
            if (事件.getDragboard().hasFiles()) {
                事件.acceptTransferModes(TransferMode.COPY);
            }
            事件.consume();
        });
        setOnDragDropped(事件 -> {
            boolean 成功 = false;
            Dragboard 拖拽板 = 事件.getDragboard();
            if (拖拽板.hasFiles()) {
                成功 = 接收外部文件(拖拽板.getFiles());
            }
            事件.setDropCompleted(成功);
            事件.consume();
        });
    }

    /**
     * 处理拖入/注入的外部文件列表：文件直接入队，文件夹递归扫描受支持的格式。
     * 返回 true 表示至少接收了一个文件。
     */
    public boolean 接收外部文件(List<File> 文件列表) {
        List<String> 待加入 = new ArrayList<>();
        if (文件列表 != null) {
            for (File 文件 : 文件列表) {
                if (文件 == null) {
                    continue;
                }
                if (文件.isDirectory()) {
                    待加入.addAll(Arrays.asList(ConversionService.扫描目录(文件.getAbsolutePath())));
                } else if (文件.isFile()) {
                    待加入.add(文件.getAbsolutePath());
                }
            }
        }
        if (待加入.isEmpty()) {
            显示错误("没有找到可转换的 CSV / JSON / YAML 文件。");
            return false;
        }
        return 应用已选文件(待加入);
    }

    private boolean 应用已选文件(List<String> 候选路径) {
        Set<String> 去重 = new LinkedHashSet<>();
        for (String 候选 : 候选路径) {
            if (候选 == null || 候选.isBlank()) {
                continue;
            }
            try {
                Path 路径 = Path.of(候选).toAbsolutePath().normalize();
                if (!Files.isRegularFile(路径)) {
                    continue;
                }
                String 文件名 = 路径.getFileName() == null ? "" : 路径.getFileName().toString();
                if (文件名.endsWith(ConversionService.备份后缀)) {
                    continue;
                }
                if (ConversionService.识别源格式(路径.toString()).isEmpty()) {
                    continue;
                }
                去重.add(路径.toString());
            } catch (InvalidPathException 忽略) {
                // 无法解析的路径直接忽略，继续接收其他文件
            }
        }
        if (去重.isEmpty()) {
            显示错误("未找到可转换的 CSV / JSON / YAML 文件。");
            return false;
        }
        已选文件列表.clear();
        已选文件列表.addAll(去重);
        状态提示.setText(" ");
        String 首个格式 = ConversionService.识别源格式(已选文件列表.get(0));
        if (!首个格式.isEmpty() && !首个格式.equals(源格式)) {
            设置格式(true, 首个格式);
        } else {
            刷新按钮状态();
            刷新文件提示();
        }
        刷新撤销按钮();
        return true;
    }

    private void 选择文件() {
        FileChooser 选择器 = new FileChooser();
        选择器.setTitle("选择要转换的 " + 源格式 + " 文件（可多选）");
        选择器.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                FormatCatalog.选择器描述(源格式), toPatterns(FormatCatalog.全部后缀(源格式))));

        Path 起始目录 = Path.of(System.getProperty("user.dir"), "test_data");
        if (Files.isDirectory(起始目录)) {
            选择器.setInitialDirectory(起始目录.toFile());
        }

        List<File> 选中列表 = 选择器.showOpenMultipleDialog(舞台);
        if (选中列表 == null || 选中列表.isEmpty()) {
            return;
        }
        List<String> 路径列表 = new ArrayList<>();
        for (File 选中 : 选中列表) {
            路径列表.add(选中.getAbsolutePath());
        }
        应用已选文件(路径列表);
    }

    private void 选择文件夹() {
        DirectoryChooser 选择器 = new DirectoryChooser();
        选择器.setTitle("选择要批量转换的文件夹（递归扫描）");
        Path 起始目录 = Path.of(System.getProperty("user.dir"), "test_data");
        if (Files.isDirectory(起始目录)) {
            选择器.setInitialDirectory(起始目录.toFile());
        }
        File 选中 = 选择器.showDialog(舞台);
        if (选中 == null) {
            return;
        }
        String[] 文件们 = ConversionService.扫描目录(选中.getAbsolutePath());
        if (文件们.length == 0) {
            显示错误("该文件夹内没有可转换的 CSV / JSON / YAML 文件。");
            return;
        }
        应用已选文件(Arrays.asList(文件们));
    }

    private String[] toPatterns(String[] 后缀) {
        String[] 结果 = new String[后缀.length];
        for (int 序号 = 0; 序号 < 后缀.length; 序号++) {
            结果[序号] = "*." + 后缀[序号];
        }
        return 结果;
    }

    private void 清除已选文件() {
        已选文件列表.clear();
        状态提示.setText(" ");
        刷新按钮状态();
        刷新文件提示();
    }

    /**
     * 刷新「已选择 / 将生成」提示。
     *
     * 之前这里只显示源文件路径，用户很容易误以为目标是同名 .json，
     * 因此把「将生成哪个文件」直接写出来，避免选错目标格式后以为转换没生效。
     */
    private void 刷新文件提示() {
        if (已选文件列表.isEmpty()) {
            文件提示.setText("尚未选择文件（也可以把文件或文件夹拖到这里）");
            文件提示.setStyle("-fx-text-fill: " + 文字色 + "; -fx-font-size: 12px; -fx-opacity: 0.75;");
            刷新队列列表();
            刷新预览();
            return;
        }
        if (已选文件列表.size() == 1) {
            String 路径 = 已选文件列表.get(0);
            String 识别 = ConversionService.识别源格式(路径);
            String 预计目标 = ConversionService.推测输出路径(路径, 目标格式);
            文件提示.setStyle("-fx-text-fill: " + 文字色 + "; -fx-font-size: 12px;");
            文件提示.setText("已选择：" + 路径 + "（" + (识别.isEmpty() ? "未识别" : 识别) + "）"
                    + (预计目标.isEmpty() ? "" : "　→　将生成：" + 预计目标));
        } else {
            文件提示.setStyle("-fx-text-fill: " + 文字色 + "; -fx-font-size: 12px;");
            文件提示.setText("已选择 " + 已选文件列表.size()
                    + " 个文件：逐个自动识别源格式，目标格式 " + 目标格式 + "，输出到各自源文件同目录。");
        }
        刷新队列列表();
        刷新预览();
    }

    /** 多条文件时才显示队列；每条显示源格式识别结果与预计输出文件名。 */
    private void 刷新队列列表() {
        boolean 多条 = 已选文件列表.size() > 1;
        队列列表.setVisible(多条);
        队列列表.setManaged(多条);
        if (!多条) {
            队列列表.getItems().clear();
            return;
        }
        List<String> 行 = new ArrayList<>();
        for (String 路径 : 已选文件列表) {
            String 源 = ConversionService.识别源格式(路径);
            String 预计 = ConversionService.推测输出路径(路径, 目标格式);
            行.add("待转换：" + 文件简称(路径) + "（" + (源.isEmpty() ? "未识别" : 源)
                    + "） → " + (预计.isEmpty() ? "无法推断输出" : 文件简称(预计)));
        }
        队列列表.getItems().setAll(行);
        队列列表.setPrefHeight(Math.min(120, Math.max(54, 行.size() * 25 + 8)));
    }

    /**
     * 刷新转换前预览：只解析第一个文件，不写入任何输出。
     * 多条文件时仍展示第 1 个文件的预览，其余文件的解析错误会在转换时进入队列结果。
     */
    private void 刷新预览() {
        if (已选文件列表.isEmpty()) {
            预览错误 = "";
            表格预览文本 = "";
            树形预览文本 = "";
            预览面板.setVisible(false);
            预览面板.setManaged(false);
            return;
        }
        String[] 结果 = ConversionService.生成预览(已选文件列表.get(0));
        预览错误 = 结果.length > 0 && 结果[0] != null ? 结果[0] : "";
        boolean 多文件 = 已选文件列表.size() > 1;
        预览面板.setVisible(true);
        预览面板.setManaged(true);
        if (!预览错误.isEmpty()) {
            预览摘要.setText((多文件 ? "默认预览第 1 个文件：" : "") + "解析错误");
            预览摘要.setStyle("-fx-text-fill: " + ThemeEngine.错误色() + "; -fx-font-size: 12px;");
            预览文本.setText(预览错误);
            表格预览文本 = "";
            树形预览文本 = "";
            表格模式按钮.setDisable(true);
            树形模式按钮.setDisable(true);
            return;
        }
        预览摘要.setStyle("-fx-text-fill: " + 文字色 + "; -fx-font-size: 12px;");
        预览摘要.setText((多文件 ? "默认预览第 1 个文件 · " : "") + 结果[1]);
        表格预览文本 = 结果[2] == null ? "" : 结果[2];
        树形预览文本 = 结果[3] == null ? "" : 结果[3];
        表格模式按钮.setDisable(false);
        树形模式按钮.setDisable(false);
        切换预览模式(true);
    }

    private void 切换预览模式(boolean 显示表格) {
        if (表格模式按钮 == null || 树形模式按钮 == null || 预览文本 == null) {
            return;
        }
        表格模式按钮.setSelected(显示表格);
        树形模式按钮.setSelected(!显示表格);
        表格模式按钮.setStyle(预览切换样式(显示表格));
        树形模式按钮.setStyle(预览切换样式(!显示表格));
        if (!预览错误.isEmpty()) {
            return;
        }
        预览文本.setText(显示表格 ? 表格预览文本 : 树形预览文本);
    }

    private void 更新队列项(int 索引, String 文本) {
        if (队列列表 != null && 索引 >= 0 && 索引 < 队列列表.getItems().size()) {
            队列列表.getItems().set(索引, 文本);
        }
    }

    private void 刷新按钮状态() {
        刷新格式按钮();
        boolean 有文件 = !已选文件列表.isEmpty();
        确认按钮.setDisable(!有文件);
        确认按钮.setStyle(操作按钮样式(true, 有文件));
    }

    // ------------------------------------------------------------------
    // 转换流程
    // ------------------------------------------------------------------

    private void 执行转换() {
        if (已选文件列表.isEmpty()) {
            return;
        }
        if (已选文件列表.size() == 1) {
            String 检测 = ConversionService.识别源格式(已选文件列表.get(0));
            if (!检测.isEmpty() && !检测.equals(源格式)) {
                设置格式(true, 检测);
            }
            String 校验 = ConversionService.校验(源格式, 目标格式);
            if (!校验.isEmpty()) {
                显示错误(校验);
                return;
            }
            刷新预览();
            if (!预览错误.isEmpty()) {
                显示错误(预览错误);
                return;
            }
        } else {
            boolean 有可转换文件 = false;
            for (String 路径 : 已选文件列表) {
                String 检测 = ConversionService.识别源格式(路径);
                if (!检测.isEmpty() && !检测.equals(目标格式)) {
                    有可转换文件 = true;
                    break;
                }
            }
            if (!有可转换文件) {
                显示错误("队列中的文件都是「" + 目标格式 + "」格式，无法转换为相同格式。");
                return;
            }
        }

        // 先问是否覆盖原文件，用户作出选择后再执行转换
        询问是否覆盖(覆盖 -> 执行并显示(覆盖));
    }

    /**
     * 执行转换并把结果写到状态栏。
     *
     * @param 覆盖 是否覆盖已存在的目标文件
     * @return 空字符串表示成功；否则是中文错误信息（成功时状态栏显示最终路径）
     */
    public String 执行并显示(boolean 覆盖) {
        if (已选文件列表.isEmpty()) {
            return "尚未选择文件。";
        }
        boolean 多文件 = 已选文件列表.size() > 1;
        int 成功数 = 0;
        int 跳过数 = 0;
        List<String> 失败列表 = new ArrayList<>();
        List<String> 本次可撤销 = new ArrayList<>();
        String 最后成功路径 = "";
        String 单个错误 = "";

        for (int 序号 = 0; 序号 < 已选文件列表.size(); 序号++) {
            String 输入路径 = 已选文件列表.get(序号);
            String 源 = ConversionService.识别源格式(输入路径);
            if (源.isEmpty()) {
                String 错误 = "无法识别源文件格式：" + 输入路径;
                单个错误 = 错误;
                失败列表.add(文件简称(输入路径) + "：" + 错误);
                if (多文件) {
                    更新队列项(序号, "✘ 失败：" + 文件简称(输入路径) + "：" + 错误);
                }
                continue;
            }
            if (源.equals(目标格式)) {
                String 错误 = "源格式与目标格式不能相同（" + 源 + "）。";
                if (!多文件) {
                    显示错误(错误);
                    return 错误;
                }
                跳过数++;
                更新队列项(序号, "↷ 跳过：" + 文件简称(输入路径) + "（源格式与目标格式相同）");
                continue;
            }

            String 预计输出 = ConversionService.计算实际输出路径(输入路径, 目标格式, 覆盖);
            boolean 原目标存在 = false;
            if (!预计输出.isEmpty()) {
                try {
                    原目标存在 = Files.exists(Path.of(预计输出));
                } catch (InvalidPathException 忽略) {
                    原目标存在 = false;
                }
            }
            String 错误;
            try {
                错误 = ConversionService.转换(输入路径, 预计输出, 覆盖);
            } catch (RuntimeException 异常) {
                // 兜底：任何未预期异常都要暴露到终端，并给用户中文提示，绝不让界面静默失败
                异常.printStackTrace();
                错误 = "转换失败（内部异常）：" + 异常.getClass().getSimpleName()
                        + (异常.getMessage() == null ? "" : " - " + 异常.getMessage());
            }

            if (错误.isEmpty()) {
                成功数++;
                最后成功路径 = 预计输出;
                boolean 有备份 = 覆盖 && 原目标存在 && ConversionService.存在备份(预计输出);
                if (有备份) {
                    本次可撤销.add(预计输出);
                }
                if (多文件) {
                    更新队列项(序号, "✔ 成功：" + 文件简称(输入路径) + " → " + 预计输出
                            + (有备份 ? "（已备份旧文件）" : ""));
                }
            } else {
                单个错误 = 错误;
                String 短错误 = 错误.replace('\n', ' ');
                if (短错误.length() > 100) {
                    短错误 = 短错误.substring(0, 100) + "…";
                }
                失败列表.add(文件简称(输入路径) + "：" + 错误);
                if (多文件) {
                    更新队列项(序号, "✘ 失败：" + 文件简称(输入路径) + "：" + 短错误);
                }
            }
        }

        if (!本次可撤销.isEmpty()) {
            可撤销目标.clear();
            可撤销目标.addAll(本次可撤销);
        }
        刷新撤销按钮();

        if (!多文件) {
            if (成功数 == 1) {
                状态提示.setStyle("-fx-text-fill: " + 强调色 + "; -fx-font-size: 12px;");
                String 文本 = "转换成功：" + 最后成功路径;
                if (!本次可撤销.isEmpty()) {
                    文本 += "（旧文件已备份为 " + ConversionService.备份路径(最后成功路径) + "，可撤销）";
                }
                状态提示.setText(文本);
                return "";
            }
            String 错误 = 单个错误.isEmpty() ? "转换未成功。" : 单个错误;
            显示错误(错误);
            return 错误;
        }

        String 摘要 = "批量转换完成：成功 " + 成功数 + "，跳过 " + 跳过数 + "，失败 " + 失败列表.size();
        if (!本次可撤销.isEmpty()) {
            摘要 += "；已备份 " + 本次可撤销.size() + " 个旧文件，可撤销";
        }
        if (失败列表.isEmpty()) {
            状态提示.setStyle("-fx-text-fill: " + 强调色 + "; -fx-font-size: 12px;");
            状态提示.setText(摘要 + "。");
            return "";
        }
        String 详情 = 摘要 + "。\n" + String.join("\n", 失败列表);
        显示错误(详情);
        return 摘要 + "。";
    }

    /**
     * 撤销最近一次覆盖成功时保存的旧文件：恢复 .jone.bak 并删除备份。
     *
     * @return 空字符串表示全部恢复；否则是中文错误信息
     */
    public String 撤销覆盖并显示() {
        if (可撤销目标.isEmpty()) {
            String 错误 = "没有可撤销的覆盖。";
            显示错误(错误);
            return 错误;
        }
        int 成功数 = 0;
        List<String> 失败信息 = new ArrayList<>();
        List<String> 剩余 = new ArrayList<>();
        for (String 目标 : new ArrayList<>(可撤销目标)) {
            String 错误 = ConversionService.撤销覆盖(目标);
            if (错误.isEmpty()) {
                成功数++;
            } else {
                失败信息.add(错误);
                剩余.add(目标);
            }
        }
        可撤销目标.clear();
        可撤销目标.addAll(剩余);
        刷新撤销按钮();
        if (失败信息.isEmpty()) {
            状态提示.setStyle("-fx-text-fill: " + 强调色 + "; -fx-font-size: 12px;");
            状态提示.setText("已撤销覆盖：恢复了 " + 成功数 + " 个文件。");
            return "";
        }
        String 信息 = "撤销完成：成功 " + 成功数 + "，失败 " + 失败信息.size() + "。\n"
                + String.join("\n", 失败信息);
        显示错误(信息);
        return 信息;
    }

    private void 刷新撤销按钮() {
        boolean 有撤销 = !可撤销目标.isEmpty();
        撤销按钮.setVisible(有撤销);
        撤销按钮.setManaged(有撤销);
        撤销按钮.setDisable(!有撤销);
    }

    /**
     * 直接注入一个已选文件（供自动化自检使用，绕开系统文件选择框）。
     */
    public void 注入已选文件(String 路径) {
        注入已选文件列表(路径 == null || 路径.isBlank() ? new String[0] : new String[]{路径});
    }

    /** 直接注入一个文件列表（供自动化自检使用）。 */
    public void 注入已选文件列表(String[] 路径们) {
        已选文件列表.clear();
        if (路径们 == null || 路径们.length == 0) {
            状态提示.setText(" ");
            刷新按钮状态();
            刷新文件提示();
            return;
        }
        应用已选文件(Arrays.asList(路径们));
    }

    /** 当前已选文件路径（未选择时为空串） */
    public String 当前已选文件() {
        return 已选文件列表.isEmpty() ? "" : 已选文件列表.get(0);
    }

    /** 当前已选文件列表（供自动化自检读取） */
    public String[] 当前已选文件列表() {
        return 已选文件列表.toArray(String[]::new);
    }

    /** 当前可撤销的覆盖目标数量（供自动化自检读取） */
    public int 当前可撤销数量() {
        return 可撤销目标.size();
    }

    /** 当前预览错误（供自动化自检读取；空串表示无错误） */
    public String 当前预览错误() {
        return 预览错误;
    }

    /** 当前预览摘要（行列数、节点数等） */
    public String 当前预览摘要() {
        return 预览摘要 == null ? "" : 预览摘要.getText();
    }

    /** 当前预览文本框内容 */
    public String 当前预览文本() {
        return 预览文本 == null ? "" : 预览文本.getText();
    }

    /** 切换预览为表格视图（供自动化自检使用） */
    public void 切换预览为表格() {
        切换预览模式(true);
    }

    /** 切换预览为树形视图（供自动化自检使用） */
    public void 切换预览为树形() {
        切换预览模式(false);
    }

    /** 触发「确认」按钮（供自动化自检走真实点击链路） */
    public void 触发确认按钮() {
        确认按钮.fire();
    }

    /** 状态栏当前文字（供自动化自检读取结果） */
    public String 当前状态文本() {
        return 状态提示.getText();
    }

    private void 显示错误(String 信息) {
        状态提示.setStyle("-fx-text-fill: " + ThemeEngine.错误色() + "; -fx-font-size: 12px;");
        状态提示.setText(信息);
    }

    /** 只取路径最后一级名字用于队列显示，避免一行被长路径撑爆。 */
    private String 文件简称(String 路径文本) {
        if (路径文本 == null || 路径文本.isBlank()) {
            return "";
        }
        try {
            Path 路径 = Path.of(路径文本);
            return 路径.getFileName() == null ? 路径文本 : 路径.getFileName().toString();
        } catch (InvalidPathException 忽略) {
            return 路径文本;
        }
    }

    /**
     * 无边框模态弹窗：询问是否覆盖原文件。
     *
     * 这里刻意使用非阻塞的 show() + 回调，而不是 showAndWait()：
     * JavaFX 在动画 / 布局处理过程中调用 showAndWait 会抛
     * IllegalStateException（showAndWait is not allowed during animation or layout processing），
     * 一旦发生在按钮回调里，异常会中断整条转换流程且界面毫无反馈。
     * 非阻塞弹窗同样具备 APPLICATION_MODAL 的输入拦截效果，且不存在该限制。
     *
     * @param 回调 用户选择结果：true = 覆盖，false = 不覆盖（自动加序号）
     */
    private void 询问是否覆盖(Consumer<Boolean> 回调) {
        Stage 弹窗 = new Stage();
        弹窗.initOwner(舞台);
        弹窗.initModality(Modality.APPLICATION_MODAL);
        弹窗.initStyle(StageStyle.TRANSPARENT);

        if (已选文件列表.isEmpty()) {
            return;
        }
        boolean 多文件 = 已选文件列表.size() > 1;
        String 标题文本 = "是否覆盖原文件";
        String 路径文本;
        if (多文件) {
            int 冲突数 = 0;
            for (String 路径 : 已选文件列表) {
                String 源 = ConversionService.识别源格式(路径);
                if (源.equals(目标格式)) {
                    continue;
                }
                String 候选 = ConversionService.推测输出路径(路径, 目标格式);
                if (!候选.isEmpty() && Files.exists(Path.of(候选))) {
                    冲突数++;
                }
            }
            标题文本 = "批量转换：是否覆盖已有文件";
            路径文本 = "共 " + 已选文件列表.size() + " 个文件；其中 " + 冲突数 + " 个目标文件已存在。";
        } else {
            // 显示期望目标本身；「否」时产生的 _1 序号是另一种结果，不应提前写成目标路径。
            路径文本 = ConversionService.推测输出路径(已选文件列表.get(0), 目标格式);
        }

        Label 标题 = new Label(标题文本);
        标题.setStyle("-fx-text-fill: " + 文字色 + "; -fx-font-size: 14px; -fx-font-weight: bold;");

        Label 路径提示 = new Label(路径文本);
        路径提示.setWrapText(true);
        路径提示.setMaxWidth(380);
        路径提示.setStyle("-fx-text-fill: " + 文字色 + "; -fx-font-size: 11px; -fx-opacity: 0.75;");

        Label 说明 = new Label("选「是」：覆盖已有目标前会先把旧文件备份为 .jone.bak，可点「撤销覆盖」恢复。\n"
                + "选「否」：已有目标自动加序号，不删除原文件。");
        说明.setWrapText(true);
        说明.setMaxWidth(380);
        说明.setStyle("-fx-text-fill: " + 文字色 + "; -fx-font-size: 11px; -fx-opacity: 0.75;");

        Button 是按钮 = new Button("是");
        是按钮.setCursor(Cursor.HAND);
        是按钮.setPrefSize(76, 32);
        是按钮.setId("覆盖确认-是");
        是按钮.setStyle("-fx-background-color: " + ThemeEngine.覆盖确认绿() + ";"
                + "-fx-background-radius: 10; -fx-text-fill: #FFFFFF; -fx-font-size: 13px;");

        Button 否按钮 = new Button("否");
        否按钮.setCursor(Cursor.HAND);
        否按钮.setPrefSize(76, 32);
        否按钮.setId("覆盖确认-否");
        否按钮.setStyle("-fx-background-color: " + ThemeEngine.覆盖取消红() + ";"
                + "-fx-background-radius: 10; -fx-text-fill: #000000; -fx-font-size: 13px;");

        boolean[] 已回调 = {false};
        是按钮.setOnAction(事件 -> {
            if (!已回调[0]) {
                已回调[0] = true;
                弹窗.close();
                回调.accept(true);
            }
        });
        否按钮.setOnAction(事件 -> {
            if (!已回调[0]) {
                已回调[0] = true;
                弹窗.close();
                回调.accept(false);
            }
        });
        // 兜底：窗口被意外关闭时按「不覆盖」处理，绝不吞掉这次转换
        弹窗.setOnHidden(事件 -> {
            if (!已回调[0]) {
                已回调[0] = true;
                回调.accept(false);
            }
        });

        HBox 按钮行 = new HBox(18, 是按钮, 否按钮);
        按钮行.setAlignment(Pos.CENTER);

        Region 间距 = new Region();
        间距.setPrefHeight(4);

        VBox 容器 = new VBox(10, 标题, 路径提示, 说明, 间距, 按钮行);
        容器.setAlignment(Pos.CENTER);
        容器.setPadding(new Insets(24, 36, 22, 36));
        容器.setStyle("-fx-background-color: " + ThemeEngine.混白(主题色, 0.97) + ";"
                + "-fx-background-radius: 14;"
                + "-fx-border-color: " + ThemeEngine.侧边栏边框色() + ";"
                + "-fx-border-radius: 14;");

        Scene 场景 = new Scene(容器);
        场景.setFill(Color.TRANSPARENT);
        弹窗.setScene(场景);
        弹窗.setOnShown(事件 -> 居中于主窗口(弹窗));
        // 非阻塞显示：模态只拦截输入，不阻塞调用线程
        弹窗.show();
        居中于主窗口(弹窗);
    }

    /** 把弹窗摆到主窗口正中央 */
    private void 居中于主窗口(Stage 弹窗) {
        if (舞台 == null) {
            return;
        }
        弹窗.setX(舞台.getX() + (舞台.getWidth() - 弹窗.getWidth()) / 2);
        弹窗.setY(舞台.getY() + (舞台.getHeight() - 弹窗.getHeight()) / 2);
    }
}
