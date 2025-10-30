# Linkage Guard Maven Plugin

一个用于检测 Spring Boot 可执行 jar 中同名类覆盖（这是一种非常不好的编码方式）问题的 Maven 插件。

## 功能特性

- 检测 Spring Boot 可执行 JAR 中的类冲突
- 生成详细的 HTML 报告
- 支持两种使用方式：Maven 插件和独立 JAR 执行

## 使用方式

### 1. 作为 Maven 插件使用

在项目的 `pom.xml` 中配置插件：

```xml
<build>
    <plugins>
        <plugin>
            <groupId>io.github.xausky</groupId>
            <artifactId>linkage-guard-maven-plugin</artifactId>
            <version>1.0-SNAPSHOT</version>
            <executions>
                <execution>
                    <goals>
                        <goal>check</goal>
                    </goals>
                </execution>
            </executions>
            <configuration>
                <outputFile>${project.build.directory}/linkage-guard-report.html</outputFile>
            </configuration>
        </plugin>
    </plugins>
</build>
```

执行命令：
```bash
mvn clean package linkage-guard:check
```

### 2. 作为独立 JAR 执行

构建项目后，可以直接使用独立 JAR 文件分析任何 Spring Boot 可执行 JAR：

```bash
# 构建项目
mvn clean package

# 使用独立 JAR 分析目标 JAR 文件
java -jar target/linkage-guard-1.0-SNAPSHOT-executable.jar -Djar=path/to/your/spring-boot-app.jar

# 指定输出报告路径
java -jar target/linkage-guard-1.0-SNAPSHOT-executable.jar -Djar=path/to/your/spring-boot-app.jar -Doutput=custom-report.html
```

## 参数说明

### Maven 插件参数

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `outputFile` | File | `${project.build.directory}/linkage-guard-report.html` | 输出的 HTML 报告文件路径 |
| `skip` | boolean | `false` | 是否跳过检查 |

### 独立执行参数

| 参数 | 说明 | 示例 |
|------|------|------|
| `-Djar` | 指定要分析的 Spring Boot JAR 文件 | `-Djar=app.jar` |
| `-Doutput` | 指定输出报告路径（可选） | `-Doutput=report.html` |

## 输出报告

插件会生成一个 HTML 报告，包含以下信息：

- **摘要信息**：项目名称、版本、检测时间、总类数、冲突类数
- **类冲突详情**：冲突类名、来源（按加载顺序）、冲突数量
- **可视化样式**：清晰的表格展示，实际会加载的来源加粗，可以排序和搜索

## 退出码

- `0`：未发现类冲突
- `1`：发现类冲突或执行出错

这便于在 CI/CD 流程中集成检查。

## 示例输出

### 无冲突情况
```
开始Linkage Guard检查...
分析jar文件: my-app-1.0.0.jar
检查完成，发现 0 个类冲突
HTML报告已生成: linkage-guard-report.html
```

### 有冲突情况
```
开始Linkage Guard检查...
分析jar文件: my-app-1.0.0.jar
检查完成，发现 3 个类冲突
HTML报告已生成: linkage-guard-report.html
```

## 技术实现

- 检测 Spring Boot 的 `BOOT-INF/classpath.idx` 文件确定依赖加载顺序
- 扫描 `BOOT-INF/classes/` 目录和 `BOOT-INF/lib/` 中的 JAR 文件
- 按类名分组，识别同名类的多个来源
- 生成符合 Spring Boot 类加载机制的冲突报告

## 构建和安装

```bash
# 构建项目
mvn clean package

# 安装到本地仓库
mvn install
```

构建后会生成两个 JAR 文件：
- `linkage-guard-maven-plugin-1.0-SNAPSHOT.jar`：Maven 插件 JAR
- `linkage-guard-1.0-SNAPSHOT-executable.jar`：可独立执行的 JAR