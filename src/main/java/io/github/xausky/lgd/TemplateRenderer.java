package io.github.xausky.lgd;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Vue HTML模板渲染器
 * 使用Vue.js作为前端框架，支持JSON数据占位符替换
 * 专门用于生成基于Vue的交互式HTML报告
 */
public class TemplateRenderer {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{(\\w+)\\}\\}");
    private static final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 渲染Vue HTML模板
     *
     * @param templatePath 模板文件路径（相对于classpath）
     * @param jsonData 要替换的JSON数据
     * @return 渲染后的Vue HTML字符串
     * @throws IOException 当读取模板文件失败时抛出
     */
    public static String renderVueTemplate(String templatePath, Map<String, Object> jsonData) throws IOException {
        // 读取Vue模板文件
        String templateContent = readTemplateContent(templatePath);

        // 替换占位符并注入Vue数据
        return injectVueData(templateContent, jsonData);
    }

    /**
     * 使用默认Vue模板渲染数据（推荐方法）
     * 该方法专门优化用于Vue.js模板，会智能注入数据到Vue应用的data()方法中
     *
     * @param jsonData 要渲染的JSON数据
     * @return 完整的Vue HTML页面
     * @throws IOException 当读取模板文件失败时抛出
     */
    public static String renderWithVueTemplate(Map<String, Object> jsonData) throws IOException {
        return renderVueTemplate("template.html", jsonData);
    }

    /**
     * 渲染HTML模板（通用方法）
     *
     * @param templatePath 模板文件路径（相对于classpath）
     * @param jsonData 要替换的JSON数据
     * @return 渲染后的HTML字符串
     * @throws IOException 当读取模板文件失败时抛出
     */
    public static String renderTemplate(String templatePath, Map<String, Object> jsonData) throws IOException {
        String templateContent = readTemplateContent(templatePath);
        return replacePlaceholders(templateContent, jsonData);
    }

    /**
     * 读取模板文件内容
     */
    private static String readTemplateContent(String templatePath) throws IOException {
        InputStream inputStream = TemplateRenderer.class.getClassLoader().getResourceAsStream(templatePath);
        if (inputStream == null) {
            throw new IOException("无法找到模板文件: " + templatePath);
        }

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8))) { // 指定字符编码

            // 使用 Stream API 收集所有行
            return reader.lines().collect(Collectors.joining(System.lineSeparator()));
        }
    }

    /**
     * 注入Vue数据到模板中
     * 简化版本：直接替换data()方法中的对应字段
     *
     * @param templateContent Vue模板内容
     * @param jsonData 要注入的JSON数据
     * @return 包含实际数据的Vue HTML
     */
    private static String injectVueData(String templateContent, Map<String, Object> jsonData) throws JsonProcessingException {
        return templateContent.replace("$INJECT_REPORT_DATA", objectMapper.writeValueAsString(jsonData));
    }

    /**
     * 替换模板中的占位符（通用方法）
     *
     * @param templateContent 模板内容
     * @param jsonData JSON数据
     * @return 替换后的内容
     */
    private static String replacePlaceholders(String templateContent, Map<String, Object> jsonData) {
        String result = templateContent;

        // 替换简单的占位符 {{key}}
        for (Map.Entry<String, Object> entry : jsonData.entrySet()) {
            String placeholder = "{{" + entry.getKey() + "}}";
            String value = convertValueToString(entry.getValue());
            result = result.replace(placeholder, value);
        }

        return result;
    }

    /**
     * 将Java值转换为JavaScript值
     * 优化了对Vue.js数据类型的支持
     */
    private static String convertToJavaScriptValue(Object value) {
        if (value == null) {
            return "null";
        } else if (value instanceof String) {
            return "\"" + escapeJavaScriptString((String) value) + "\"";
        } else if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        } else if (value instanceof Map) {
            try {
                return objectMapper.writeValueAsString(value);
            } catch (Exception e) {
                return "{}";
            }
        } else if (value instanceof java.util.List) {
            try {
                return objectMapper.writeValueAsString(value);
            } catch (Exception e) {
                return "[]";
            }
        } else {
            return "\"" + value.toString() + "\"";
        }
    }

    /**
     * 将值转换为字符串
     */
    private static String convertValueToString(Object value) {
        if (value == null) {
            return "";
        } else if (value instanceof Map || value instanceof java.util.List) {
            try {
                return objectMapper.writeValueAsString(value);
            } catch (Exception e) {
                return value.toString();
            }
        } else {
            return value.toString();
        }
    }

    /**
     * 转义JavaScript字符串
     */
    private static String escapeJavaScriptString(String str) {
        if (str == null) {
            return "";
        }
        return str.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("'", "\\'")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }
}