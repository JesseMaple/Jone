package com.jone.convert;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * XML 编解码器：不依赖额外库，使用 JDK 自带 DOM。
 *
 * 为了在 XML ↔ JSON/YAML/CSV 之间保留值类型，写入时用 type 属性标注：
 * object / array / number / boolean / null；普通字符串不标 type。
 * 对象的字段变成子元素；不是合法 XML 名称的字段（空格、数字开头等）写成
 * {@code <entry key="原字段名">}。数组使用 {@code <... type="array"><item>...}。
 *
 * 解析时禁用 DOCTYPE 与外部实体，不接受 XXE。
 */
final class XmlCodec {

    private XmlCodec() {
        throw new UnsupportedOperationException("工具类禁止实例化");
    }

    static Object 解析(String 文本) throws 转换异常 {
        if (文本 == null || 文本.isBlank()) {
            throw new 转换异常("XML 内容为空，无法解析。");
        }
        try {
            DocumentBuilder 构造器 = 新构造器();
            构造器.setErrorHandler(new ErrorHandler() {
                @Override
                public void warning(SAXParseException 异常) {
                }

                @Override
                public void error(SAXParseException 异常) throws SAXException {
                    throw 异常;
                }

                @Override
                public void fatalError(SAXParseException 异常) throws SAXException {
                    throw 异常;
                }
            });
            Document 文档 = 构造器.parse(new InputSource(new StringReader(文本)));
            Element 根 = 文档.getDocumentElement();
            if (根 == null) {
                throw new 转换异常("XML 格式非法：缺少根元素。");
            }
            return 读元素(根);
        } catch (SAXParseException 异常) {
            throw new 转换异常("XML 格式非法：" + 简明原因(异常), 异常);
        } catch (SAXException | IOException | ParserConfigurationException 异常) {
            throw new 转换异常("XML 解析失败：" + 简明原因(异常), 异常);
        } catch (RuntimeException 异常) {
            throw new 转换异常("XML 格式非法：" + (异常.getMessage() == null ? "无法解析结构" : 异常.getMessage()), 异常);
        }
    }

    private static DocumentBuilder 新构造器() throws ParserConfigurationException {
        DocumentBuilderFactory 工厂 = DocumentBuilderFactory.newInstance();
        工厂.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        工厂.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        工厂.setFeature("http://xml.org/sax/features/external-general-entities", false);
        工厂.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        工厂.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        工厂.setXIncludeAware(false);
        工厂.setExpandEntityReferences(false);
        return 工厂.newDocumentBuilder();
    }

    /** 读取一个元素为原生值；元素的标签名由父级决定，本方法只负责内容与 type。 */
    private static Object 读元素(Element 元素) {
        String 类型 = 元素.getAttribute("type");
        List<Element> 子元素 = 子元素列表(元素);

        if ("array".equals(类型)) {
            List<Object> 列表 = new ArrayList<>();
            for (Element 子 : 子元素) {
                列表.add(读元素(子));
            }
            return 列表;
        }
        if ("object".equals(类型) || !子元素.isEmpty()) {
            Map<String, Object> 映射 = new LinkedHashMap<>();
            for (Element 子 : 子元素) {
                String 名称 = "entry".equals(子.getTagName()) && 子.hasAttribute("key")
                        ? 子.getAttribute("key") : 子.getTagName();
                if (映射.containsKey(名称)) {
                    throw new IllegalArgumentException("存在重复字段：" + 名称);
                }
                映射.put(名称, 读元素(子));
            }
            return 映射;
        }

        String 文本 = 元素.getTextContent();
        return switch (类型) {
            case "null" -> null;
            case "boolean" -> Boolean.parseBoolean(文本.trim());
            case "number" -> 解析数字(文本.trim());
            default -> 文本;
        };
    }

    private static Object 解析数字(String 文本) {
        try {
            if (文本.indexOf('.') >= 0 || 文本.indexOf('e') >= 0 || 文本.indexOf('E') >= 0) {
                return Double.valueOf(文本);
            }
            return Long.valueOf(文本);
        } catch (NumberFormatException 异常) {
            try {
                return new BigDecimal(文本);
            } catch (NumberFormatException 再次异常) {
                throw new IllegalArgumentException("不是合法数字：" + 文本);
            }
        }
    }

    private static List<Element> 子元素列表(Element 元素) {
        List<Element> 结果 = new ArrayList<>();
        NodeList 子节点 = 元素.getChildNodes();
        for (int i = 0; i < 子节点.getLength(); i++) {
            Node 节点 = 子节点.item(i);
            if (节点 instanceof Element 子元素) {
                结果.add(子元素);
            }
        }
        return 结果;
    }

    /** 把原生结构生成为带 XML 声明的文本。 */
    static String 生成(Object 数据) throws 转换异常 {
        try {
            DocumentBuilder 构造器 = 新构造器();
            Document 文档 = 构造器.newDocument();
            Element 根 = 文档.createElement("root");
            文档.appendChild(根);
            写值(文档, 根, 数据, true);

            Transformer 转换器 = TransformerFactory.newInstance().newTransformer();
            转换器.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            转换器.setOutputProperty(OutputKeys.INDENT, "yes");
            转换器.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            转换器.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
            StringWriter 输出 = new StringWriter();
            转换器.transform(new DOMSource(文档), new StreamResult(输出));
            return 输出.toString();
        } catch (ParserConfigurationException | TransformerException 异常) {
            throw new 转换异常("XML 生成失败：" + 简明原因(异常), 异常);
        } catch (IllegalArgumentException 异常) {
            throw new 转换异常("XML 生成失败：" + 异常.getMessage(), 异常);
        }
    }

    private static void 写值(Document 文档, Element 元素, Object 值, boolean 是根) {
        if (值 instanceof Map<?, ?> 映射) {
            元素.setAttribute("type", "object");
            for (Map.Entry<?, ?> 条目 : 映射.entrySet()) {
                String 名称 = String.valueOf(条目.getKey());
                Element 子 = 创建字段元素(文档, 名称);
                写值(文档, 子, 条目.getValue(), false);
                元素.appendChild(子);
            }
            return;
        }
        if (值 instanceof List<?> 列表) {
            元素.setAttribute("type", "array");
            for (Object 项 : 列表) {
                Element 子 = 文档.createElement("item");
                写值(文档, 子, 项, false);
                元素.appendChild(子);
            }
            return;
        }
        if (值 == null) {
            元素.setAttribute("type", "null");
            return;
        }
        if (值 instanceof Boolean 布尔值) {
            元素.setAttribute("type", "boolean");
            元素.appendChild(文档.createTextNode(布尔值 ? "true" : "false"));
            return;
        }
        if (值 instanceof Number 数字) {
            元素.setAttribute("type", "number");
            元素.appendChild(文档.createTextNode(数字文本(数字)));
            return;
        }
        if (值 instanceof String 文本) {
            // 字符串不写 type，是 XML 中最自然的文本形态。
            if (!文本.isEmpty()) {
                元素.appendChild(文档.createTextNode(文本));
            }
            return;
        }
        元素.setAttribute("type", "string");
        元素.appendChild(文档.createTextNode(String.valueOf(值)));
    }

    private static String 数字文本(Number 数字) {
        if (数字 instanceof BigDecimal 高精小数) {
            return 高精小数.toPlainString();
        }
        if (数字 instanceof BigInteger 大整数) {
            return 大整数.toString();
        }
        return String.valueOf(数字);
    }

    private static Element 创建字段元素(Document 文档, String 名称) {
        if (是合法XML名(名称)) {
            return 文档.createElement(名称);
        }
        Element 元素 = 文档.createElement("entry");
        元素.setAttribute("key", 名称);
        return 元素;
    }

    private static boolean 是合法XML名(String 名称) {
        if (名称 == null || 名称.isEmpty()) {
            return false;
        }
        if (名称.toLowerCase(Locale.ROOT).startsWith("xml")) {
            return false; // XML 规范保留 xml 前缀
        }
        int 首 = 名称.codePointAt(0);
        if (!(Character.isLetter(首) || 首 == '_')) {
            return false;
        }
        for (int i = Character.charCount(首); i < 名称.length(); ) {
            int 码点 = 名称.codePointAt(i);
            if (!(Character.isLetterOrDigit(码点) || 码点 == '_' || 码点 == '-' || 码点 == '.')) {
                return false;
            }
            i += Character.charCount(码点);
        }
        return true;
    }

    private static String 简明原因(Throwable 异常) {
        String 信息 = 异常.getMessage();
        if (信息 == null || 信息.isBlank()) {
            return 异常.getClass().getSimpleName();
        }
        int 换行 = 信息.indexOf('\n');
        return 换行 > 0 ? 信息.substring(0, 换行) : 信息;
    }
}
