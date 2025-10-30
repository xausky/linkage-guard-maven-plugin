package io.github.xausky.lgd;

import java.io.*;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import javax.xml.parsers.*;
import javax.xml.xpath.*;
import org.w3c.dom.*;
import org.xml.sax.InputSource;

/**
 * 类冲突分析器，包含核心分析逻辑
 */
public class LinkageGuardAnalyzer {

    /**
     * 分析jar包中的类冲突
     */
    public Map<String, LinkedList<String>> analyzeJar(File jarFile) throws IOException {
        Map<String, LinkedList<String>> conflictMap = new HashMap<>();

        try (JarFile jar = new JarFile(jarFile)) {

            // 2. 读取classpath.idx文件获取依赖顺序
            List<String> classpathOrder = readClasspathIndex(jar);

            // 3. 扫描classes下的class文件
            scanClassesDirectory(jar, conflictMap, "classes");

            // 4. 按classpath.idx顺序扫描BOOT-INF/lib下的jar包
            scanBootInfLib(jar, conflictMap, classpathOrder);
        }

        return conflictMap;
    }

    /**
     * 生成HTML报告（使用Vue模板）
     */
    public void generateHtmlReport(Map<String, LinkedList<String>> conflictMap, File outputFile, String jarName) throws IOException {
        // 确保输出目录存在
        File parentDir = outputFile.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            parentDir.mkdirs();
        }

        // 准备Vue模板数据
        Map<String, Object> templateData = prepareTemplateData(conflictMap, jarName);

        // 使用Vue模板渲染器生成HTML
        String htmlContent = TemplateRenderer.renderWithVueTemplate(templateData);

        // 写入文件
        Files.write(outputFile.toPath(), htmlContent.getBytes("UTF-8"));
    }

    /**
     * 准备Vue模板所需的数据（只传递基本数据，其他由Vue计算）
     */
    private Map<String, Object> prepareTemplateData(Map<String, LinkedList<String>> conflictMap, String jarName) {
        // 只过滤出冲突数大于2的类
        Map<String, LinkedList<String>> severeConflicts = new HashMap<>();
        for (Map.Entry<String, LinkedList<String>> entry : conflictMap.entrySet()) {
            if (entry.getValue().size() > 1) {
                severeConflicts.put(entry.getKey(), entry.getValue());
            }
        }

        // 构建最简化的模板数据
        Map<String, Object> templateData = new HashMap<>();
        templateData.put("timestamp", DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").format(LocalDateTime.now()));
        templateData.put("totalClasses", conflictMap.size());
        templateData.put("conflictMap", severeConflicts);
        templateData.put("jarName", jarName);

        return templateData;
    }

    
    /**
     * 读取classpath.idx文件
     */
    private List<String> readClasspathIndex(JarFile jar) {
        List<String> order = new ArrayList<>();
        JarEntry idxEntry = jar.getJarEntry("BOOT-INF/classpath.idx");

        if (idxEntry == null) {
            System.out.println("警告: 未找到BOOT-INF/classpath.idx文件");
            return order;
        }

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(jar.getInputStream(idxEntry)))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.contains("\"")) {
                    // 提取jar文件名
                    String fileName = line.split("\"")[1];
                    if (fileName.endsWith(".jar")) {
                        order.add(fileName.substring(fileName.lastIndexOf('/') + 1));
                    }
                }
            }
        } catch (IOException e) {
            System.out.println("警告: 读取classpath.idx文件时出错: " + e.getMessage());
        }

        return order;
    }

    /**
     * 扫描classes目录下的class文件
     */
    private void scanClassesDirectory(JarFile jar, Map<String, LinkedList<String>> conflictMap,
                                    String coordinates) {
        Enumeration<JarEntry> entries = jar.entries();
        while (entries.hasMoreElements()) {
            JarEntry entry = entries.nextElement();
            String name = entry.getName();

            if (name.startsWith("BOOT-INF/classes/") && name.endsWith(".class")) {
                String className = name.substring("BOOT-INF/classes/".length())
                                    .replace('/', '.')
                                    .replace(".class", "");

                conflictMap.computeIfAbsent(className, k -> new LinkedList<>()).add(coordinates);
            }
        }
    }

    /**
     * 扫描BOOT-INF/lib下的jar包
     */
    private void scanBootInfLib(JarFile jar, Map<String, LinkedList<String>> conflictMap,
                               List<String> classpathOrder) {
        // 按classpath.idx顺序处理
        for (String jarName : classpathOrder) {
            String jarPath = "BOOT-INF/lib/" + jarName;
            JarEntry libEntry = jar.getJarEntry(jarPath);

            if (libEntry != null) {
                try {
                    // 传递原始jar名称作为fallback，实际坐标将从pom.xml中提取
                    scanJarEntry(jar, libEntry, conflictMap, jarName);
                } catch (IOException e) {
                    System.out.println("警告: 处理依赖jar包时出错: " + jarName + ", " + e.getMessage());
                }
            }
        }
    }

    
    /**
     * 从jar包的META-INF/maven目录下的pom.xml文件提取坐标（实际实现）
     */
    private String extractCoordinatesFromPomXml(java.util.jar.JarInputStream jarStream) {
        try {
            java.util.jar.JarEntry entry;
            while ((entry = jarStream.getNextJarEntry()) != null) {
                String name = entry.getName();

                // 匹配 META-INF/maven/**/pom.xml
                if (name.startsWith("META-INF/maven/") && name.endsWith("/pom.xml")) {
                    // 读取pom.xml内容
                    StringBuilder pomContent = new StringBuilder();
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(jarStream))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            pomContent.append(line).append("\n");
                        }
                    }

                    // 解析pom.xml获取groupId、artifactId、version
                    return parsePomXml(pomContent.toString());
                }
            }
        } catch (IOException e) {
            System.out.println("警告: 读取pom.xml文件时出错: " + e.getMessage());
        }

        return null;
    }

    /**
     * 解析pom.xml内容提取Maven坐标
     */
    private String parsePomXml(String pomContent) {
        try {
            // 创建DocumentBuilderFactory
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);

            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new InputSource(new StringReader(pomContent)));

            // 创建XPath
            XPathFactory xpathFactory = XPathFactory.newInstance();
            XPath xpath = xpathFactory.newXPath();

            // 解析groupId - 首先尝试获取groupId，如果没有则尝试parent/groupId
            String groupId = xpath.evaluate("/project/groupId", doc);
            if (groupId == null || groupId.trim().isEmpty()) {
                groupId = xpath.evaluate("/project/parent/groupId", doc);
            }

            // 解析artifactId
            String artifactId = xpath.evaluate("/project/artifactId", doc);

            // 解析version - 首先尝试获取version，如果没有则尝试parent/version
            String version = xpath.evaluate("/project/version", doc);
            if (version == null || version.trim().isEmpty()) {
                version = xpath.evaluate("/project/parent/version", doc);
            }

            // 清理提取的值
            if (groupId != null) groupId = groupId.trim();
            if (artifactId != null) artifactId = artifactId.trim();
            if (version != null) version = version.trim();

            if (groupId != null && !groupId.isEmpty() &&
                artifactId != null && !artifactId.isEmpty() &&
                version != null && !version.isEmpty()) {
                return groupId + ":" + artifactId + ":" + version;
            }

        } catch (ParserConfigurationException | XPathExpressionException | IOException | org.xml.sax.SAXException e) {
            System.out.println("警告: 解析pom.xml时出错: " + e.getMessage());
        }

        return null;
    }

    /**
     * 扫描jar包中的class文件
     */
    private void scanJarEntry(JarFile parentJar, JarEntry jarEntry,
                            Map<String, LinkedList<String>> conflictMap,
                            String jarName) throws IOException {

        try (InputStream is = parentJar.getInputStream(jarEntry);
             java.util.jar.JarInputStream jarStream = new java.util.jar.JarInputStream(is)) {

            // 首先尝试从pom.xml获取实际的Maven坐标
            String actualCoordinates = extractCoordinatesFromPomXml(jarStream);
            if (actualCoordinates == null) {
                return;
            }

            actualCoordinates =  actualCoordinates.trim() + "(" + jarName + ")";

            // 重新创建JarInputStream来扫描class文件
            try (InputStream is2 = parentJar.getInputStream(jarEntry);
                 java.util.jar.JarInputStream classStream = new java.util.jar.JarInputStream(is2)) {

                java.util.jar.JarEntry entry;
                while ((entry = classStream.getNextJarEntry()) != null) {
                    String name = entry.getName();

                    if (name.endsWith(".class") && !name.startsWith("META-INF/")) {
                        String className = name.replace('/', '.').replace(".class", "");

                        // 跳过内部类（包含$的类名）
                        if (!className.contains("$") && !className.equals("module-info")) {
                            conflictMap.computeIfAbsent(className, k -> new LinkedList<>()).add(actualCoordinates);
                        }
                    }
                }
            }
        }
    }

    /**
     * HTML转义
     */
    private String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&#x27;");
    }
}