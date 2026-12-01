# 02｜JDK、Maven、IDEA：建立可重复的 Java 开发环境

> 系列：Java 独立编码、全栈交付与运维进阶 · 阶段 0
>
> 前置：完成第 01 篇的标题规则与能力诊断；能够阅读类、方法和条件分支。
>
> 本篇交付：一个从命令行编译、运行的最小 Maven 工程，以及环境版本记录和调试记录。建议安排 2～3 小时，安装和首次依赖下载可能另外耗时。
>
> 内容性质：独立教学实现。以下工程文件由读者按正文创建，文章不依赖四个参考项目。
>
> 验证说明：写作环境未检测到可用 Java Runtime，`mvn` 命令也不存在；本篇代码与输出用于复现实验，示例输出均为预期结果，没有声称已在本机完成 Java 构建。

一个项目在 IDEA 里能运行，换一个终端却提示找不到类；或者终端可以编译，IDEA 导入后出现版本不支持。这类问题经常发生在业务代码之前。

解决它，需要把源码到程序运行的过程展开。IDEA 帮我们操作这条链路，Maven 描述并执行构建过程，JDK 提供编译与运行工具。只有它们使用的版本、目录和参数一致，另一个终端才有机会重现相同结果。

## 1. 从源码到运行，分别由谁负责

先看本篇实际会经过的链路：

```mermaid
flowchart LR
    A[.java 源码] -->|javac 或 Maven 编译插件| B[.class 字节码]
    B -->|java 指定 classpath 和主类| C[JVM 执行]
    B -->|Maven JAR 插件| D[包含字节码的 JAR]
    D -->|java -jar| C
```

JDK 是开发工具集合，包含 `javac`、`java` 等工具。JVM 负责加载和执行字节码。命令 `java` 启动运行环境，命令 `javac` 编译源码；这两个命令可以因为 PATH 配置错误指向不同安装目录。

Maven 本身也运行在 JVM 上，还会调用编译、测试、打包插件。IDEA 则有 Project SDK、语言级别、Maven Runner JDK 等设置。它们没有天然保证指向同一个 JDK。

对有前端经验的读者，可以把 Maven 构建类比为“声明依赖并执行构建任务”。不过 Maven 的插件、生命周期、仓库与 Java 编译目标有自己的规则；JAR 通常也不是把所有运行依赖自动打包进去的前端 bundle。

## 2. 固定编译目标，也固定运行环境

本篇选择 **JDK 21、不使用预览特性**。它满足大纲的教学基线，也能覆盖后续新业务练习。

需要同时记录三个信息：

| 信息 | 本篇选择 | 意义 |
|---|---|---|
| 执行构建的 JDK | 21 | Maven 和编译插件实际在哪个运行环境工作 |
| 编译目标 | `--release 21` | 约束语言、字节码和该版本的标准库 API |
| 运行程序的 JDK | 21 | 验证生成的程序在目标环境运行 |

`--release 21` 不会替你下载或切换 JDK。它也不能保证第三方依赖全部兼容 Java 21，那仍需要检查依赖和运行结果。

Java 17 的字节码版本是 61，Java 21 是 65。把本篇编译出的类交给 Java 17 运行，典型结果是 `UnsupportedClassVersionError`。这是运行版本与字节码不匹配，应该修正实际运行 JDK，或有计划地重新选择编译目标和依赖。

另一个常见错误是 `release version 21 not supported`：编译器自身可能来自 Java 17。此时先看 `mvn -version`，不要靠随机修改 POM 消除错误。

### 2.1 后续 Spring Boot 的选择也要写明理由

2026-11-19 核对的官方项目页面展示 Spring Boot **4.1.2**；支持表中 4.1.x 的开源支持结束月份为 2027-07。对应系统要求页面说明最低 Java 17、Maven 3.6.3。因此，Java 21 与本篇 Maven 3.9.9 满足它公布的基本要求。

后续独立 Spring Boot 练习暂定固定 **4.1.2**，到第 16 篇实际建立服务时复核依赖和支持状态。本篇 POM 不引入 Spring Boot：当前验证的是普通 Java 编译、运行与测试。

原项目版本单独处理：笔记原后端是 Java 17／Boot 2.7.18；RPC `version6` 是 Java 17／Boot 3.3.5；Mini-Spring `version2` 编译目标为 Java 17；网盘对照快照是 Java 21／Boot 3.2.2。它们的配置是阅读依据，不能直接变成新项目的依赖组合。

本轮新增的必学 IWW 企业仓库，根 POM 编译基线为 **Java 17／Boot 3.4.5**，Dockerfile 运行 **JRE 21**。本篇增加 I0 版本对照：阅读 `/Users/00572507/Desktop/java/pom.xml`、BOM 与 Server POM，解释聚合模块、`${revision}`、flatten、Lombok／MapStruct 处理器和 `-parameters`。原快照使用自己的配置，不把它合并进下面的普通 Java 工程；编译目标为 17、运行环境为 21，本身不等于版本错误，仍需确认实际依赖与运行结果。

Boot 4 与旧项目使用的框架、Servlet、测试模块和配置存在差异。后续示例需要按选定版本独立编写，迁移专题再集中讨论这些差异；不能把旧 POM 换一个 Boot 版本就宣布完成迁移。官方兼容范围也不等于本课程已经通过所有库的集成测试。

## 3. 先检查工具，再处理安装

以下命令以 macOS／Linux 的 Bash 为例。在终端执行：

```bash
java -version
javac -version
mvn -version
command -v java
command -v javac
command -v mvn
```

真正需要观察的是：`java` 与 `javac` 的主版本是否为 21；Maven 是否为选定的 3.9.9；`mvn -version` 显示的 Java 版本和 Java home 是否符合预期。

macOS 的 `/usr/bin/java` 可能只是系统入口，存在这个文件不代表已经安装可用 JDK。`Unable to locate a Java Runtime` 应归类为环境缺失。

如果缺少工具，从 [Eclipse Temurin](https://adoptium.net/temurin/releases/?version=21) 等正规发行渠道安装与你的 CPU 架构对应的 JDK 21；从 [Apache Maven 下载页](https://maven.apache.org/download.cgi)或其归档取得本篇固定的 Maven 3.9.9。记录来源与校验信息。IDEA 使用能够识别 JDK 21 的版本，并记录完整版本号。

Maven 的 PATH 需要包含所安装 Maven 的 `bin` 目录；`JAVA_HOME` 应指向 JDK 根目录，而不是 `bin` 或某个 `java` 文件。这里不假定你的工具装在统一位置。

macOS 安装完成后，可以用系统工具选择 JDK 21：

```bash
export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
export PATH="$JAVA_HOME/bin:$PATH"
java -version
javac -version
mvn -version
```

这段只影响当前终端。新终端要重新设置，或在自己的 shell 配置中维护经过验证的配置。`java -version` 通常把版本信息输出到标准错误流，后续保存证据时要同时捕获它。

本篇固定 Java 主版本；具体 JDK 发行商、完整补丁版本、架构和 IDEA 版本以你真实安装的结果写入环境记录。不要把“21”伪装成精确补丁锁定，后续安全更新也需要重新验证。

## 4. 明确文章路径和教学工程路径

当前三篇正文位于：

```text
/Users/00572507/Desktop/project/RAGNexus-main/java/docs/blogs/
```

下面创建的 `java-learning/` 是独立教学目录，不接入当前路径中其他工程的服务或配置。若在另一台机器复现，只替换第一行工作区路径，后续保持相对布局一致。

```bash
cd /Users/00572507/Desktop/project/RAGNexus-main/java
export JAVA_LEARNING_ROOT="$PWD/java-learning"
mkdir -p "$JAVA_LEARNING_ROOT/labs/M0-java-baseline/src/main/java/dev/javalearning/baseline"
mkdir -p "$JAVA_LEARNING_ROOT/evidence/M0"
cd "$JAVA_LEARNING_ROOT/labs/M0-java-baseline"
```

创建后的最小布局是：

```text
java-learning/
├── labs/
│   └── M0-java-baseline/
│       ├── pom.xml
│       └── src/main/java/dev/javalearning/baseline/
│           ├── App.java
│           └── TitlePolicy.java
└── evidence/
    └── M0/
```

后面的文件路径都相对于 `M0-java-baseline/`，运行命令也以该目录为工作目录。换终端时重新设置 `JAVA_LEARNING_ROOT` 并进入这个目录，不要在 `docs/blogs/` 执行 Maven。

## 5. 先实现标题契约，再建立构建

第 01 篇已经定义：去掉首尾 Java 空白、拒绝空标题、上限 20 个码点、保留内部空格。下面是一份参考实现，先与自己的自测代码比较。

文件 `src/main/java/dev/javalearning/baseline/TitlePolicy.java`：

```java
package dev.javalearning.baseline;

public final class TitlePolicy {
    public static final int MAX_CODE_POINTS = 20;

    public String normalize(String rawTitle) {
        if (rawTitle == null) {
            throw new IllegalArgumentException("title must not be null");
        }

        String normalized = rawTitle.strip();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("title must not be blank");
        }

        int length = normalized.codePointCount(0, normalized.length());
        if (length > MAX_CODE_POINTS) {
            throw new IllegalArgumentException("title exceeds 20 code points");
        }
        return normalized;
    }
}
```

文件 `src/main/java/dev/javalearning/baseline/App.java`：

```java
package dev.javalearning.baseline;

public final class App {
    public static void main(String[] args) {
        if (args.length != 1) {
            throw new IllegalArgumentException("provide exactly one title argument");
        }
        String title = new TitlePolicy().normalize(args[0]);
        System.out.println("normalized=" + title);
    }
}
```

这个实现没有共享可变状态、文件或外部服务。输入上限是教学规则，不是整个笔记产品的最终规格；后续 HTTP 阶段还需要限制请求体大小。这里的 `strip()` 也不承担 HTML 消毒或完整内容安全职责。

### 5.1 先直接使用 JDK 跑一次

在工程目录执行：

```bash
mkdir -p out
javac --release 21 -encoding UTF-8 -d out src/main/java/dev/javalearning/baseline/TitlePolicy.java src/main/java/dev/javalearning/baseline/App.java
java -cp out dev.javalearning.baseline.App "  Java 笔记  "
```

预期输出：

```text
normalized=Java 笔记
```

`package dev.javalearning.baseline` 决定类的完整名字。`-d out` 让编译器在输出目录建立对应包结构，`-cp out` 指向包结构的根。

因此，运行时写的是 `dev.javalearning.baseline.App`，不能把 `out/dev/javalearning/baseline` 误当成 classpath 根，再只写 `App`。Maven 的源码目录是约定；直接调用 `javac` 时，包声明与输出位置仍遵守 Java 自己的规则。

本篇使用 classpath，不创建 `module-info.java`。Maven 多模块是构建组织，JPMS 是 Java 模块系统，两者不是同一个机制；现在也没有需要统一添加 `--add-opens` 的实验。

## 6. 用 POM 描述同一条构建链

在工程根创建以下完整 `pom.xml`。JUnit 依赖和测试插件先固定下来，第三篇再创建测试文件。

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <groupId>dev.javalearning</groupId>
    <artifactId>m0-java-baseline</artifactId>
    <version>0.1.0</version>

    <properties>
        <maven.compiler.release>21</maven.compiler.release>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
        <project.reporting.outputEncoding>UTF-8</project.reporting.outputEncoding>
        <junit.version>5.11.4</junit.version>
    </properties>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>org.junit</groupId>
                <artifactId>junit-bom</artifactId>
                <version>${junit.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>

    <dependencies>
        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-clean-plugin</artifactId>
                <version>3.4.0</version>
            </plugin>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-resources-plugin</artifactId>
                <version>3.3.1</version>
            </plugin>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <version>3.13.0</version>
            </plugin>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-surefire-plugin</artifactId>
                <version>3.5.2</version>
                <configuration>
                    <failIfNoTests>true</failIfNoTests>
                </configuration>
            </plugin>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-jar-plugin</artifactId>
                <version>3.4.2</version>
                <configuration>
                    <archive>
                        <manifest>
                            <mainClass>dev.javalearning.baseline.App</mainClass>
                        </manifest>
                    </archive>
                </configuration>
            </plugin>
        </plugins>
    </build>
</project>
```

这里的依赖和插件版本是教学复现选择，不能称为 2026 年最新版本或未经审核的生产推荐。

### 6.1 生命周期与 goal 怎样配合

`compile`、`test`、`package`、`verify` 是默认生命周期中的阶段。执行 `package` 会依次经过编译、测试再打包；`clean` 属于另一个生命周期，负责清理 Maven 构建输出。插件 goal 是具体动作，由生命周期绑定或显式命令调用。

先执行：

```bash
mvn -B clean compile
java -cp target/classes dev.javalearning.baseline.App "  Java 笔记  "
```

接着打包运行：

```bash
mvn -B -DskipTests package
java -jar target/m0-java-baseline-0.1.0.jar "  Java 笔记  "
```

这里显式跳过测试，是因为第二篇还没有测试文件，而 POM 已配置“零测试视为失败”。**这条命令只验证打包与主类入口，不能作为测试通过证据。** 第三篇补齐测试后，验收命令改为不带跳过参数的 `clean verify`。

JAR 的 Manifest 记录主类，所以可以使用 `java -jar`。本工程没有运行时第三方依赖，因此普通 JAR 就能完成演示。加入外部库后，普通 JAR 不会自动包含所有依赖，需要另行安排运行 classpath 或打包方案。

### 6.2 依赖、插件和 BOM 各自做什么

JUnit 是测试依赖，`scope=test` 表示它用于测试编译与运行，生产主程序不应依赖它。Surefire 是执行测试的插件。BOM 导入一组相关依赖的版本约束，保持 JUnit 组件版本协同。

`dependencyManagement` 不会凭空引入库，所以 POM 仍需要在 `dependencies` 中声明 `junit-jupiter`。导入 BOM 也不是升级所有库或消除全部冲突的开关。

用固定插件版本查看实际解析结果：

```bash
mvn -B org.apache.maven.plugins:maven-dependency-plugin:3.8.1:tree
mvn -B org.apache.maven.plugins:maven-help-plugin:3.5.1:effective-pom -Doutput=target/effective-pom.xml
```

依赖树回答“谁带来了哪个版本”，effective POM 回答“继承、默认和管理规则合并后，实际配置是什么”。Maven 一般按最近路径决定冲突版本，相同深度还涉及声明顺序，依赖管理会影响选择；最终以解析结果为准。

如果遇到 `NoSuchMethodError`，应检查编译时与运行时实际加载的库版本，而不只看源码 import。`NoClassDefFoundError` 则可能涉及缺少运行依赖或类初始化失败，要继续读 cause，不能统一解释成依赖没下载。

## 7. 让 IDEA 与命令行使用同一套条件

从工程的 `pom.xml` 导入 IDEA，逐项核对：

| 设置位置 | 本篇要求 |
|---|---|
| Project SDK | JDK 21 |
| Project language level | 21，不开启预览 |
| Maven 使用的发行版 | 3.9.9，或后续生成的固定 Wrapper |
| Maven importer／runner JDK | 与教学构建 JDK 一致 |
| App 运行配置 JRE | JDK 21 |
| Main class | `dev.javalearning.baseline.App` |
| Program arguments | `"  Java 笔记  "`，作为一个参数 |
| Working directory | `java-learning/labs/M0-java-baseline` |

不同 IDEA 版本的菜单位置会变化，核对设置含义即可。工作目录目前对纯函数输出影响不大，但到文件读写阶段，它会直接影响相对路径。

调试时在 `TitlePolicy.normalize` 中设置两个断点：`rawTitle.strip()` 和长度判断。观察 `rawTitle`、`normalized`、`length`，再分别运行正常标题、空白标题和 21 个 `a`。

不要只截一张断点图。记录一次完整变化：输入是什么、停在哪一行、局部变量是什么、最终返回还是抛出异常。这个记录才能说明你追踪过方法行为。

## 8. 隔离 Java 17 原项目和 Java 21 新练习

复制旧项目配置最容易带来混淆：终端切成 Java 17，IDEA 仍是 21；旧目录残留 `target`，误以为当前源码刚刚构建过；为 CGLIB 实验加过 `--add-opens`，随后把它带到所有项目。

建议为两类工程分别维护终端会话和 IDEA 项目设置。macOS 下，进入原项目时可以在单独终端切换：

```bash
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
export PATH="$JAVA_HOME/bin:$PATH"
mvn -version
```

回到新练习，再使用第 3 节的 Java 21 设置，并重新核对 Maven。原项目以自己的完整 commit 和 POM 为准，不在本篇给全部旧模块升级。

JDK Toolchains 可以在复杂构建中进一步明确编译 JDK；Maven Wrapper 可以固定 Maven 发行版。它们分别解决不同问题，Wrapper 不会安装 JDK。

如希望把 Maven 分发版本写入工程，可以在本篇工程中执行：

```bash
mvn -B org.apache.maven.plugins:maven-wrapper-plugin:3.3.2:wrapper -Dmaven=3.9.9
./mvnw -version
```

随后提交生成的 Wrapper 文件并核对下载 URL 与校验配置；验收命令可统一替换为 `./mvnw`。本篇前面的命令以已安装的 `mvn` 为基线，首次 Wrapper 下载同样需要网络。

## 9. 留下一份真实版本记录

在 `java-learning/evidence/M0/` 写环境记录。先保存工具输出：

```bash
mkdir -p "$JAVA_LEARNING_ROOT/evidence/M0"
java -version > "$JAVA_LEARNING_ROOT/evidence/M0/java-version.txt" 2>&1
javac -version > "$JAVA_LEARNING_ROOT/evidence/M0/javac-version.txt" 2>&1
mvn -version > "$JAVA_LEARNING_ROOT/evidence/M0/maven-version.txt" 2>&1
```

再写一条 ADR，也就是简短的技术决策记录：说明问题、决定、理由、代价和何时复核。内容可按以下结构组织。

| 项目 | 决定与状态 |
|---|---|
| JDK | 教学主版本 21；发行商、精确补丁和架构从实际安装记录补齐 |
| 编译与运行 | `release=21`，本阶段运行也用 JDK 21，无预览特性 |
| Maven | 3.9.9；可用 Wrapper 进一步固定分发版本 |
| 测试 | JUnit 5.11.4、Surefire 3.5.2；第 03 篇执行验证 |
| 构建插件 | 采用本篇 POM 中的显式版本，实际解析结果保存到证据目录 |
| 后续 Spring Boot | 暂定 4.1.2，Java 21；官方基础要求已核对，集成兼容性待第 16 篇验证 |
| 后续消息实验 | 本地教学预选 RocketMQ Broker 5.3.1 与经典 `rocketmq-client` 5.3.1；直接 SDK 接入，不使用 Spring Cloud Stream Binder；第 70 篇复核支持状态并验证协议、确认、重试与恢复 |
| 旧项目 | 独立 Java 17／21 环境、原 POM 和完整 commit，不能并入新练习依赖 |
| IWW 必学仓库 | `/Users/00572507/Desktop/java`，commit `e99bcf74a4ccdfc8c03e51e9afa25f028c92d630`；Java 17／Boot 3.4.5；源码读取时默认 profile 指向 master，运行与数据环境待隔离验证 |
| 代价与复核 | 旧教程与新框架示例需要转换；长周期课程在引入组件和公开部署前更新 ADR 并回归 |

消息版本在这里用于避免将来随意混搭 Broker、客户端和 Binder。当前不安装消息代理，也没有宣称该组合已运行或适合公开部署。到对应篇目如果支持或兼容性检查需要变更，就记录新决定和证据，而不是静默替换。

固定版本主要提高可定位性；完整可重复构建还涉及 JDK 补丁、仓库镜像、settings、操作系统与依赖解析等条件，本阶段先记录能控制的部分。

## 10. 本篇验收与下一步

在新终端中重新设置 JDK 和教学根目录，进入 `M0-java-baseline/`，重复以下检查：

- `java`、`javac`、`mvn -version` 与环境记录一致。
- `mvn -B clean compile` 成功，`java -cp target/classes ...` 输出规范化标题。
- 本阶段的显式跳过测试打包成功，JAR 能运行；报告注明“未执行测试”。
- IDEA 中能追踪一次正常输入和一次异常输入，命令行行为一致。
- 能解释一个具体版本问题，例如 Java 21 字节码为什么不能交给 Java 17 执行。

本篇还没有验证标题规则是否全面正确。下一篇会增加 JUnit 用例，确认正常、边界和异常输入，并通过故意失败实验证明测试确实执行了。

I0 还要留下 IWW 与新练习的版本对照，说明根 POM 测试跳过和 profile 风险；不直接运行它的 master／uat 企业配置。完整源码阅读入口见 [IWW 仓库阅读记录](../IWW-仓库阅读与学习映射.md)。

上一篇：[01｜前端开发者转 Java：四个项目如何组成学习路线](./01-前端开发者转Java-四个项目如何组成学习路线.md)。

下一篇：[03｜从“跑过一次”到可信基线：JUnit 与项目验收](./03-从跑过一次到可信基线-JUnit与项目验收.md)。

## 参考资料

- [Java 官方 JDK 学习资料](https://dev.java/learn/getting-started/)与 [javac 21 文档](https://docs.oracle.com/en/java/javase/21/docs/specs/man/javac.html)：工具与 `--release`。
- [Maven 生命周期](https://maven.apache.org/guides/introduction/introduction-to-the-lifecycle.html)、[依赖机制](https://maven.apache.org/guides/introduction/introduction-to-dependency-mechanism.html)与 [Maven Wrapper](https://maven.apache.org/wrapper/)：构建、依赖与分发版本。
- [Spring Boot 项目支持信息](https://spring.io/projects/spring-boot#support)与 [系统要求](https://docs.spring.io/spring-boot/system-requirements.html)：本篇于 2026-11-19 读取；页面会更新，后续应按采用的具体版本重新核对。
