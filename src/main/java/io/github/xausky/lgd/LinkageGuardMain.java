package io.github.xausky.lgd;

import java.io.*;
import java.util.*;

/**
 * 独立的主类，用于通过 -Djar=xxx.jar 参数直接执行类冲突检测
 */
public class LinkageGuardMain {

    public static void main(String[] args) {
        String jarPath = System.getProperty("jar");
        String outputPath = System.getProperty("output");

        if (jarPath == null || jarPath.trim().isEmpty()) {
            System.err.println("错误: 请通过 -Djar=xxx.jar 参数指定要分析的jar文件");
            System.err.println("用法: java -jar linkage-guard.jar -Djar=xxx.jar [-Doutput=report.html]");
            System.exit(1);
        }

        File jarFile = new File(jarPath);
        if (!jarFile.exists()) {
            System.err.println("错误: 指定的jar文件不存在: " + jarPath);
            System.exit(1);
        }

        if (!jarFile.getName().endsWith(".jar")) {
            System.err.println("错误: 指定的文件不是jar文件: " + jarPath);
            System.exit(1);
        }

        // 默认输出文件路径
        File outputFile;
        if (outputPath != null && !outputPath.trim().isEmpty()) {
            outputFile = new File(outputPath);
        } else {
            outputFile = new File("linkage-guard-report.html");
        }

        System.out.println("开始Linkage Guard检查...");
        System.out.println("分析jar文件: " + jarFile.getName());

        try {
            // 创建检测器实例并执行分析
            LinkageGuardAnalyzer analyzer = new LinkageGuardAnalyzer();
            Map<String, LinkedList<String>> conflictMap = analyzer.analyzeJar(jarFile);

            // 生成HTML报告
            analyzer.generateHtmlReport(conflictMap, outputFile, jarFile.getName());

            int conflictCount = (int) conflictMap.values().stream()
                    .filter(list -> list.size() > 1)
                    .count();

            System.out.println(String.format("检查完成，发现 %d 个类冲突", conflictCount));
            System.out.println("HTML报告已生成: " + outputFile.getAbsolutePath());

            // 如果有冲突，退出码为1，方便CI/CD集成
            if (conflictCount > 0) {
                System.exit(1);
            }

        } catch (IOException e) {
            System.err.println("分析jar包时发生错误: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}