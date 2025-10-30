package io.github.xausky.lgd;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.*;
import org.apache.maven.project.MavenProject;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * Maven插件用于检测Spring Boot可执行jar中的同名类覆盖问题
 */
@Mojo(name = "check",
      defaultPhase = LifecyclePhase.PACKAGE,
      requiresDependencyResolution = ResolutionScope.NONE,
      threadSafe = true)
public class LinkageGuardMojo extends AbstractMojo {

    /**
     * 输出的HTML报告文件路径
     */
    @Parameter(property = "outputFile",
               defaultValue = "${project.build.directory}/linkage-guard-report.html",
               required = false)
    private File outputFile;

    /**
     * Maven项目实例
     */
    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    private MavenProject project;

    /**
     * 是否跳过检查
     */
    @Parameter(property = "skip", defaultValue = "false")
    private boolean skip;

    public void execute() throws MojoExecutionException {
        if (skip) {
            getLog().info("跳过Linkage Guard检查");
            return;
        }

        getLog().info("开始Linkage Guard检查...");

        // 查找Spring Boot打包的可执行jar文件
        File executableJar = findExecutableJar();
        if (executableJar == null) {
            throw new MojoExecutionException("未找到Spring Boot可执行jar文件");
        }

        getLog().info("分析jar文件: " + executableJar.getName());

        try {
            // 使用分析器分析jar包中的类冲突
            LinkageGuardAnalyzer analyzer = new LinkageGuardAnalyzer();
            Map<String, LinkedList<String>> conflictMap = analyzer.analyzeJar(executableJar);

            // 生成HTML报告
            analyzer.generateHtmlReport(conflictMap, outputFile, project.getName() + "-" + project.getVersion() + ".jar");

            int conflictCount = (int) conflictMap.values().stream()
                    .filter(list -> list.size() > 1)
                    .count();

            getLog().info(String.format("检查完成，发现 %d 个类冲突", conflictCount));
            getLog().info("HTML报告已生成: " + outputFile.getAbsolutePath());

        } catch (IOException e) {
            throw new MojoExecutionException("分析jar包时发生错误", e);
        }
    }

    /**
     * 查找Spring Boot可执行jar文件
     */
    private File findExecutableJar() {
        // 在target目录下查找jar文件
        File targetDir = new File(project.getBuild().getDirectory());
        File[] jarFiles = targetDir.listFiles((dir, name) ->
            name.endsWith(".jar") && !name.contains("-sources") && !name.contains("-javadoc"));

        if (jarFiles == null || jarFiles.length == 0) {
            return null;
        }

        // 返回最新的jar文件
        return Arrays.stream(jarFiles)
                .max(Comparator.comparingLong(File::lastModified))
                .orElse(null);
    }
}