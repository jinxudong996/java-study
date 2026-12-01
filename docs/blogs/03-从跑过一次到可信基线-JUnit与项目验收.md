# 03｜从“跑过一次”到可信基线：JUnit 与项目验收

> 系列：Java 独立编码、全栈交付与运维进阶 · 阶段 0
>
> 前置：完成第 02 篇，能够从命令行编译、运行 `M0-java-baseline`，并追踪 `TitlePolicy.normalize`。
>
> 本篇交付：标题规则的最小测试集、一次故意失败与恢复实验，以及首次基线报告。建议安排 2～3 小时，重点是观察断言与报告。
>
> 内容性质：独立教学实现与课程新增验收实验。单元测试只验证本篇规则，原项目、Web 和数据库能力另行记录。
>
> 验证说明：写作环境没有可用 Java／Maven，本篇运行输出和测试计数是按示例推导的预期；读者应执行命令保存自己的实际报告。本文没有将预期结果写成已实测成果。

上一篇，命令行已经能把 `"  Java 笔记  "` 输出为 `"Java 笔记"`。这证明工具、主类入口和一个输入能够协作，还没有证明 20 个 emoji、空白字符串或 `null` 都被正确处理。

更进一步：如果代码写错，测试是否会失败？如果 Maven 根本没有发现测试，我们是否能识别？如果依赖下载失败，我们是否误以为业务逻辑错了？

可信基线需要同时回答这些问题。它包含明确契约、自动断言、干净构建、实际测试报告和可定位的代码版本。

## 1. 把“看输出”改成“验证契约”

仍然使用前两篇的标题规则：

- `null`、清理后的空标题、超过 20 个码点的标题，抛出 `IllegalArgumentException`。
- 只去掉首尾 Java 空白，保留内部空格和大小写。
- 长度按 Unicode 码点计数，上限包含 20。

下面两个验证方法的可靠程度不同：

```java
System.out.println(policy.normalize("  Java 笔记  "));
```

```java
assertEquals("Java 笔记", policy.normalize("  Java 笔记  "));
```

前者需要人观察，后者把预期写成可执行约束。结果不一致时，JUnit 会记录失败，Maven 能据此返回非零退出码。

测试链路如下：

```mermaid
flowchart LR
    A[Maven test 阶段] --> B[Surefire 测试插件]
    B --> C[JUnit Platform 与 Jupiter 引擎]
    C --> D[创建测试对象与 fixture]
    D --> E[调用业务方法]
    E --> F[执行断言]
    F --> G[报告与退出状态]
```

JUnit 不是只添加一个 `@Test` 就完成的机制。测试引擎需要存在，文件需要被构建工具发现，断言需要对应需求，报告还需要确认真的执行过。

对前端读者，可以把断言类比为 Jest／Vitest 的 `expect`，把 fixture 理解为每次测试的准备数据与对象。不过 Java 的测试发现、编译目录、测试引擎与 Maven 阶段需要单独检查。

## 2. 沿用同一个工程，避免三篇各自搭一套

本篇在第 02 篇的工程中增加一个文件：

```text
java-learning/labs/M0-java-baseline/
├── pom.xml                         沿用第 02 篇
├── src/main/java/dev/javalearning/baseline/
│   ├── App.java                     沿用第 02 篇
│   └── TitlePolicy.java             沿用第 02 篇
└── src/test/java/dev/javalearning/baseline/
    └── TitlePolicyTest.java         本篇新增
```

先重新确认终端工作目录。下列命令使用当前工作区的实际位置；另一台机器只替换第一行路径：

```bash
cd /Users/00572507/Desktop/project/RAGNexus-main/java
export JAVA_LEARNING_ROOT="$PWD/java-learning"
cd "$JAVA_LEARNING_ROOT/labs/M0-java-baseline"
mkdir -p src/test/java/dev/javalearning/baseline
mkdir -p "$JAVA_LEARNING_ROOT/evidence/M0"
```

JUnit 版本仍为 5.11.4、Surefire 仍为 3.5.2。不要一边首次写测试，一边随机切换测试平台版本。

## 3. 先确定测试矩阵，再写测试代码

测试输入来自契约中的边界，不需要提前研究实现细节。

| 场景 | 输入 | 需要证明的行为 |
|---|---|---|
| 常规规范化 | 首尾带空格的标题 | 返回清理后的值 |
| 内部内容 | 带两个内部空格的标题 | 内部空格不变 |
| 缺失输入 | `null` | 明确抛出约定异常 |
| 空输入 | 空字符串、空格、制表与换行 | 统一拒绝 |
| 上限 | 20 个 `a` | 允许 |
| 上限之外 | 21 个 `a` | 拒绝 |
| UTF-16 反例 | 20／21 个 emoji | 以码点数判断 |
| 操作顺序 | 首尾空白加 20 个 `a` | 先清理，再限长 |

“只测试普通标题”会漏掉边界；“把实现中的每一行条件复制进测试”又容易让相同错误出现在两边。这里直接写固定输入和预期，不在测试里重新实现限长算法。

## 4. 编写正常、边界和异常测试

创建 `src/test/java/dev/javalearning/baseline/TitlePolicyTest.java`，内容如下：

```java
package dev.javalearning.baseline;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TitlePolicyTest {
    private TitlePolicy policy;

    @BeforeEach
    void setUp() {
        policy = new TitlePolicy();
    }

    @Test
    void trimsOuterWhitespace() {
        assertEquals("Java 笔记", policy.normalize("  Java 笔记  "));
    }

    @Test
    void preservesInnerWhitespaceAndCase() {
        assertEquals("Java  API", policy.normalize("Java  API"));
    }

    @Test
    void rejectsNull() {
        assertThrows(IllegalArgumentException.class,
                () -> policy.normalize(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\t\n"})
    void rejectsBlankTitle(String input) {
        assertThrows(IllegalArgumentException.class,
                () -> policy.normalize(input));
    }

    @Test
    void acceptsExactlyTwentyCodePoints() {
        String title = "a".repeat(20);
        assertEquals(title, policy.normalize(title));
    }

    @Test
    void rejectsTwentyOneCodePoints() {
        assertThrows(IllegalArgumentException.class,
                () -> policy.normalize("a".repeat(21)));
    }

    @Test
    void countsEmojiAsCodePoints() {
        String twentyEmoji = "🙂".repeat(20);
        assertEquals(twentyEmoji, policy.normalize(twentyEmoji));
        assertThrows(IllegalArgumentException.class,
                () -> policy.normalize("🙂".repeat(21)));
    }

    @Test
    void checksLengthAfterStripping() {
        String title = "a".repeat(20);
        assertEquals(title, policy.normalize("  " + title + "  "));
    }
}
```

### 4.1 fixture 怎样避免测试互相影响

`@BeforeEach` 在每个测试执行前准备一个 `TitlePolicy`，这就是本篇的 fixture。参数化测试的每次输入调用也会执行准备步骤。

当前 `TitlePolicy` 没有可变状态，准备动作很轻。后续改成内存笔记仓库时，同样的原则更重要：每个用例从自己的数据开始，不依赖上一条测试留下的笔记，也不依赖测试执行顺序。

JUnit Jupiter 默认每个测试方法使用新的测试实例；显式 fixture 仍有助于说明准备过程。以后如果调整生命周期或复用外部资源，要重新检查状态隔离。

### 4.2 异常测试需要包住真正会失败的调用

`assertThrows` 接收一个可执行动作，因此业务调用写在 lambda 内部。如果先执行 `policy.normalize(null)`，异常会在断言之前发生，测试就无法用预期异常表达契约。

本篇验证的是异常类型，错误消息暂未列入稳定外部契约。`assertThrows` 允许所指定类型的子类；如果业务要求精确类型，可以使用 `assertThrowsExactly`。这类选择需要由契约决定。

### 4.3 参数化测试的数量按执行输入计算

代码里有 7 个普通 `@Test` 方法，另有一个包含 3 个输入的参数化测试。因此，按这份代码运行，**预期执行 10 个测试用例**。

这个计数用于核对测试是否被发现，不能变成机械的达标数字。增加一个有价值的用例，预期数量就应该随之更新；有 100 条重复断言也不能证明授权或事务正确。

## 5. 第一次从干净构建运行测试

在 `M0-java-baseline/` 执行：

```bash
mvn -B clean verify
```

本工程预期出现类似汇总：

```text
Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

这段是预期示例，实际日志可能存在参数化测试分组等显示差异。请以本次产生的汇总、XML 和退出码核对，不能复制本文输出充当自己的报告。

`clean` 清理 Maven 的 `target`，避免读取前一次构建留下的报告。它不清理第 02 篇直接编译的 `out`，但本次 Maven 测试也不从 `out` 加载类。

执行之后检查：

```text
target/surefire-reports/
├── dev.javalearning.baseline.TitlePolicyTest.txt
└── TEST-dev.javalearning.baseline.TitlePolicyTest.xml
```

至少确认：报告属于当前命令；测试总数符合当前测试集；`failures`、`errors`、`skipped` 为 0；报告中包含预期用例；退出码为 0。`BUILD SUCCESS` 需要与这些条件一起看。

### 5.1 保存日志时，保留 Maven 的退出状态

将输出通过 `tee` 保存时，默认管道退出码可能来自最后一个命令。Bash 可以用 `PIPESTATUS` 保存 Maven 的实际状态：

```bash
set -o pipefail
mvn -B clean verify 2>&1 | tee "$JAVA_LEARNING_ROOT/evidence/M0/01-initial-pass.log"
maven_status=${PIPESTATUS[0]}
printf '%s\n' "$maven_status" > "$JAVA_LEARNING_ROOT/evidence/M0/01-initial-pass.exit-code.txt"
```

赋值必须紧接管道，其他命令会覆盖 `PIPESTATUS`。如果 Maven 返回非零，先排查原因，不能因为日志文件写入成功就写“基线通过”。

确认测试成功后，保存原始报告：

```bash
mkdir -p "$JAVA_LEARNING_ROOT/evidence/M0/01-initial-pass"
cp target/surefire-reports/TEST-*.xml "$JAVA_LEARNING_ROOT/evidence/M0/01-initial-pass/"
cp target/surefire-reports/*.txt "$JAVA_LEARNING_ROOT/evidence/M0/01-initial-pass/"
```

如果构建在测试发现之前就失败，报告可能不存在。此时保留日志和失败状态，不执行上述复制，也不创建一份假的成功 XML。

## 6. 用两次故意失败确认基线能发现问题

绿色结果还需要一个反向实验。下面的改动只在独立教学工程中临时进行，每次保存报告后恢复原文件。

### 6.1 先让断言故意错误

临时把 `trimsOuterWhitespace` 的预期改成不正确的值：

```java
assertEquals("错误的预期", policy.normalize("  Java 笔记  "));
```

只运行这个方法：

```bash
set -o pipefail
mvn -B -Dtest=TitlePolicyTest#trimsOuterWhitespace clean test 2>&1 | tee "$JAVA_LEARNING_ROOT/evidence/M0/02-assertion-failure.log"
maven_status=${PIPESTATUS[0]}
printf '%s\n' "$maven_status" > "$JAVA_LEARNING_ROOT/evidence/M0/02-assertion-failure.exit-code.txt"
```

预期只有这一个测试被执行，发生断言失败，Maven 返回非零状态。阅读 expected、actual 和失败行号，确认它们指向刚才的改动。保存这次报告，再把预期恢复为 `"Java 笔记"`。

这一实验主要证明：测试发现、执行和断言失败能够传递到构建结果。

### 6.2 再故意破坏实现

保持测试不变，临时把 `TitlePolicy` 的判断从：

```java
if (length > MAX_CODE_POINTS) {
```

改成：

```java
if (length >= MAX_CODE_POINTS) {
```

然后执行完整测试集：

```bash
set -o pipefail
mvn -B clean test 2>&1 | tee "$JAVA_LEARNING_ROOT/evidence/M0/03-implementation-failure.log"
maven_status=${PIPESTATUS[0]}
printf '%s\n' "$maven_status" > "$JAVA_LEARNING_ROOT/evidence/M0/03-implementation-failure.exit-code.txt"
```

预期“恰好 20 个码点”“20 个 emoji”“清理后恰好 20 个码点”对应的测试无法通过。它们应证明实现违反了“上限包含 20”的契约。

这几项可能被报告为 `Errors`，因为在期望正常返回的测试中抛出了未预期异常；不必为了与示例中的 `Failures` 字样一致而改测试。关键是完整测试执行过、相关用例失败、构建返回非零。

将代码恢复为 `>`，再执行：

```bash
mvn -B clean verify
java -jar target/m0-java-baseline-0.1.0.jar "  Java 笔记  "
```

预期测试集重新通过，命令行仍输出规范化标题。再保存一份 `04-restored-pass` 日志、退出码与报告。每轮报告要在下一次 `clean` 之前归档，不能用最终绿报告覆盖故意失败的证据。

故意错误断言验证的是测试基础设施；故意错误实现验证的是关键断言确实约束业务行为。这两个实验都很小，却能够防止“测试一直绿，所以一定正确”的误判。

## 7. 识别零测试、跳过测试和历史结果

第 02 篇的 POM 已配置：

```xml
<configuration>
    <failIfNoTests>true</failIfNoTests>
</configuration>
```

它用于拒绝没有发现任何测试的情况。不过它不是万能门禁：显式跳过测试时，仍可能得到构建成功。

| 情况 | 发生了什么 | 能否作为本篇通过证据 |
|---|---|---|
| 无跳过参数的 `clean verify`，10 条全部通过 | 执行并验证本篇测试集 | 可以，还要核对报告和代码版本 |
| `-DskipTests` | 测试代码通常仍编译，测试执行被跳过 | 不可以 |
| `-Dmaven.test.skip=true` | 本工程涉及的测试编译与执行都可被跳过 | 不可以 |
| `@Disabled` 或报告有 skipped | 部分测试没有执行 | 本篇基线不接受；其他阶段需要解释有意跳过的边界 |
| 只运行一个 `-Dtest=...` | 只验证选定子集 | 可以用于定位，不能代替完整基线 |
| 有旧 XML，但本次未运行测试 | 只证明历史目录中存在文件 | 不可以 |
| Maven 在编译或下载阶段失败 | 测试可能尚未开始 | 不能写“业务测试失败”或“测试通过” |

Surefire 通常发现 `Test*`、`*Test`、`*Tests`、`*TestCase` 这样的测试类。文件需要位于测试源码目录，并包含对应测试引擎能够识别的用例。

可以额外执行一次不存在的测试选择：

```bash
mvn -B -Dtest=DoesNotExist test
```

在本篇固定的 Surefire 配置下，预期由于没有匹配的指定测试而失败。这里使用的是 Surefire 的指定测试检查规则，不能通过添加忽略参数把它改成验收成功。排查结束后恢复完整 `clean verify`。

## 8. 失败先分层，再决定改什么

本篇测试链路中，不同位置发生的失败需要不同处理。

| 类别 | 典型现象 | 下一步证据 | 应先处理什么 |
|---|---|---|---|
| 工具与环境 | 找不到 Java、Maven，`release 21` 不支持 | 工具版本、Java home、实际命令路径 | 安装和选择正确工具 |
| 依赖与配置 | artifact 下载失败、测试引擎缺失、没有发现测试 | Maven 日志、POM、依赖树、测试位置 | 仓库访问、依赖及发现规则 |
| 编译 | 方法不存在、类型错误、语法错误 | 编译器输出和源码行号 | 修复类型或代码，确认编译 API 版本 |
| 逻辑 | expected 与 actual 不同、未预期异常 | 用例输入、堆栈、断点变量 | 检查契约和实现 |
| 外部系统，后续阶段 | 数据库拒绝连接、端口冲突、消息代理不可用 | 外部服务日志、健康状态和配置 | 先恢复依赖，再判断业务行为 |

不要用“都是测试失败”覆盖全部问题。编译没有成功，业务断言就没有执行；数据库没启动，也不能凭连接异常断言事务实现不正确。

定位时先阅读最早的有效错误和 cause，再用断点观察触发条件。当前标题实验无需网络、线程池或数据库，因此断言失败可以集中检查纯函数的输入与返回。

## 9. 单元测试现在负责什么，后续还需要什么

`TitlePolicyTest` 在一个 JVM 内直接调用规则方法，不启动服务器、不连接数据库，这是单元测试。没有必要为这段纯函数先启动 Spring。

它的通过边界需要说清楚：

| 测试层次 | 后续应验证的内容 | 本篇状态 |
|---|---|---|
| 单元 | 标题规则、业务分支、状态变化 | 本篇提供标题规则用例，执行状态由实际报告确认 |
| Web／契约 | JSON 绑定、参数校验、状态码、认证和对象授权 | 尚未建立 HTTP 服务，未验证 |
| 数据库集成 | SQL、约束、事务回滚、并发和迁移 | 尚未引入数据库，未验证 |
| 端到端 | 页面操作经过 API 与存储后形成正确业务结果 | 尚未建立完整应用，未验证 |
| 故障与运维 | 依赖不可用、重启、发布、告警与恢复 | 后续阶段完成，未验证 |

比如，标题规则拒绝空输入，不代表 HTTP 接口已经返回约定的 400；测试内存对象，也不能证明 MySQL 的唯一约束和事务行为。不同层次需要各自留下证据。

本篇不用压测一个标题方法，也不使用 `Thread.sleep` 制造测试等待。需要研究并发时，再通过同步工具控制交错顺序；需要测试时间规则时，再引入可控时钟。

## 10. 锁定来源，让报告能够回到对应代码

测试报告需要回答“测的是哪份代码”。至少分开记录教学实现和原项目。

### 10.1 教学代码版本与工作区状态

当前文章工作区本身没有 Git 仓库。只有在你创建并提交独立教学仓库后，才能记录该仓库的 commit；不能把父目录名字或原项目 commit 当成自己的代码版本。

如果教学根目录已经使用 Git，在其中执行：

```bash
cd "$JAVA_LEARNING_ROOT"
git rev-parse HEAD
git status --short
git diff
```

`HEAD` 标识已提交快照，但不能自动代表未提交改动。故意失败实验期间，如果没有为临时变更生成 commit，就同时保存 diff 和原始测试日志；没有 Git 时，可以保存本轮源码副本与文件校验值，报告注明“未使用 Git”。

### 10.2 原项目分别记录完整 commit

四个参考项目按大纲来源建立记录。以下状态只继承大纲已经确认的事实：

| 项目 | 代码入口 | 来源锁定状态 | 本篇验证状态 |
|---|---|---|---|
| [卡码笔记](https://github.com/youngyangyang04/kamanotes) | 后端及对应文档 | 当前大纲有部分文件 SHA，完整 commit 待实际取用时记录 | 未运行 |
| [Mini-Spring](https://github.com/youngyangyang04/mini-spring) | `version2` | 第三版教程对应此目录；完整 commit 待记录 | 未运行 |
| [Java RPC](https://github.com/youngyangyang04/RPC-Java) | 前序版本与 `version6` | 具体章节可能交叉；完整 commit 待记录 | 未运行 |
| [卡码网盘](https://github.com/youngyangyang04/NetworkDisk) | 大纲固定快照 | `7dfc05719670984f0af58b0d0531e89da9d45e8c` | 大纲有抽查，本篇未构建或部署 |
| IWW 必学企业仓库 | `/Users/00572507/Desktop/java`，`iww-portal-service` | `e99bcf74a4ccdfc8c03e51e9afa25f028c92d630`；读取时 Git 工作区无改动 | 已静态阅读代表链路，未执行测试 |

实际取用某个参考仓库时，在那个仓库目录中运行 `git rev-parse HEAD` 和 `git status --short`，再记录入口、环境与验证范围。分支名会移动，文件 SHA 标识单个对象，也不能代替整仓库 commit。

M0 无需把四个仓库全部启动。完整 commit 暂未取得的项目保持待锁定状态，在分析该源码前补齐。网盘原始 SQL 尚缺只影响按原 DDL 完整复现，不影响本篇纯 Java 实验。

### 10.3 IWW 的现成测试为什么还不能作为基线

本篇增加 I0 阅读任务：对照 IWW 根 POM、`DictTypeServiceImplTest` 与框架的 `BaseDbUnitTest`。根 POM 的 Surefire 管理配置包含 `skipTests`、`skipExec` 和测试排除规则；字典测试虽然使用 Spring、Mapper 和 fixture，也不能因此断言它们已经执行。

`BaseDbUnitTest` 使用 H2，模块的 unit-test 配置设置了 MySQL 兼容模式。它能帮助验证部分 Mapper 与 Service 行为，但不能代替真实 PostgreSQL 的序列、方言、约束、锁和事务回归，也不覆盖 MongoDB 查询与 Web 权限。

当前先记录“测试启用与真实数据库回归计划”：在专用教学副本核对 effective POM，覆盖跳过和排除设置，确认发现的用例与失败传播；第 15／22／68 篇再补相应真实数据库。原仓库只读，本文没有修改其 POM、执行测试或连接企业环境。源码与静态发现见 [IWW 仓库阅读记录](../IWW-仓库阅读与学习映射.md)。

## 11. 首次基线报告写什么

完成上述命令后，在 `java-learning/evidence/M0/` 归档：

```text
evidence/M0/
├── java-version.txt
├── javac-version.txt
├── maven-version.txt
├── 01-initial-pass.log
├── 01-initial-pass.exit-code.txt
├── 01-initial-pass/                  首次报告
├── 02-assertion-failure.log
├── 02-assertion-failure.exit-code.txt
├── 02-assertion-failure/             故意错误断言的报告与 diff
├── 03-implementation-failure.log
├── 03-implementation-failure.exit-code.txt
├── 03-implementation-failure/        故意错误实现的报告与 diff
├── 04-restored-pass.log
├── 04-restored-pass.exit-code.txt
├── 04-restored-pass/                 恢复后的报告
└── baseline-report.md
```

目录名对应实验轮次，每一轮都保存自己的实际报告。`baseline-report.md` 可以按下面的结构填写，**这是一份模板，不是已经完成的运行报告**：

```markdown
# M0 首次基线报告

- 执行时间与时区：待填写。
- 操作系统、架构：待填写。
- JDK 发行商和完整版本、Maven、IDEA 版本：待填写。
- 教学代码 commit、dirty 状态，或源码副本位置：待填写。
- 工程工作目录：待填写。
- 完整验收命令：mvn -B clean verify。
- 是否存在跳过参数、Disabled 用例或 profile：待核对。

| 实验 | 实际执行数 | failures/errors/skipped | Maven 退出码 | 证据 |
|---|---:|---|---:|---|
| 首次完整测试 | 待填写 | 待填写 | 待填写 | 待填写 |
| 故意错误断言 | 待填写 | 待填写 | 待填写 | 待填写 |
| 故意错误实现 | 待填写 | 待填写 | 待填写 | 待填写 |
| 恢复后完整测试 | 待填写 | 待填写 | 待填写 | 待填写 |

## 失败定位

记录触发输入、关键堆栈或断点变量、违反的契约和恢复方式。

## 已验证能力

仅填写实际执行过且证据匹配的内容。

## 未验证与已知限制

HTTP、对象权限、数据库、并发、部署和恢复尚未覆盖。
原项目未构建；部分来源完整 commit 待取用时锁定。

## 下一步

进入第 04 篇，自行设计内存笔记模型；沿用测试和证据习惯。
```

失败结果也属于基线。保留它，才能说明门禁如何发现问题；恢复后通过的结果则说明错误确实被修正。

## 12. 最小 CI 计划：先让同一个命令自动执行

如果独立教学仓库后续托管在 GitHub，可以在根目录创建 `.github/workflows/m0-baseline.yml`，让推送和 PR 执行同一套构建。以下是未部署的示例，假设 `labs/` 位于该独立仓库根目录，并且已经按第 02 篇生成、提交 Maven 3.9.9 的 Wrapper，`mvnw` 具有可执行权限：

```yaml
name: M0 Java baseline

on: [push, pull_request]

permissions:
  contents: read

jobs:
  test:
    runs-on: ubuntu-latest
    defaults:
      run:
        working-directory: labs/M0-java-baseline
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
      - name: Show tool versions
        run: |
          java -version
          javac -version
          ./mvnw -version
      - name: Verify
        run: ./mvnw -B clean verify
      - name: Preserve test reports
        if: always()
        uses: actions/upload-artifact@v4
        with:
          name: m0-surefire-reports
          path: labs/M0-java-baseline/target/surefire-reports/
          if-no-files-found: warn
```

`run` 的工作目录以工程为准，而上传报告的 `path` 相对于 checkout 根目录，两者不能混写。报告上传使用 `always()`，让失败后的证据也有机会保留；编译前失败时没有测试报告，需要同时查看构建日志。

这个计划只验证普通 Java 工程。实际启用前核对 Actions 的维护与运行环境兼容性，并固定经过审核的完整 action commit；这里的主版本标签以及 `ubuntu-latest`、JDK 21 安装结果还会变化。要求更严格复现时，继续固定 runner 条件和 JDK 补丁并记录证据。

CI 通过工程内的 Wrapper 选择 Maven 3.9.9，命令行为与本地 `mvn -B clean verify` 保持一致。没有生成 Wrapper 时先完成第 02 篇的对应步骤；这份流水线不会替你安装数据库或完成后续发布和回滚。

## 13. M0 什么时候算完成

阶段 0 的完成条件，是自己能够演示下面这条链：

```text
明确标题规则 → 命令行构建 → 正常测试通过 → 故意错误被发现
→ 断点解释原因 → 恢复后重新通过 → 报告能定位代码版本
```

最终核对以下事项：

- 不依赖 IDEA 按钮，也能编译、运行和执行完整测试。
- 正常、空输入、相邻长度边界和 emoji 反例有明确断言。
- 故意错误断言与故意错误实现会使构建失败，恢复后完整测试通过。
- 零测试、跳过测试、旧报告和未执行的能力没有被记作成功。
- 环境、教学代码、原项目来源与实际运行报告分别记录。

本篇只建立了可以继续扩展的测试与验收基线。下一篇开始设计笔记领域模型，随后实现接口、存储和集合操作；届时每次增加行为，都沿用“契约、实现、测试、失败定位、证据”的方法。

上一篇：[02｜JDK、Maven、IDEA：建立可重复的 Java 开发环境](./02-JDK-Maven-IDEA-建立可重复的Java开发环境.md)。

下一篇题目：04｜从 TypeScript 对象到 Java 领域模型。M0 未完成时，可以停在这里修最小缺口；不必用更大的框架项目掩盖当前问题。

## 参考资料

- [JUnit 5.11.4 用户指南](https://docs.junit.org/5.11.4/user-guide/)：测试生命周期、断言与参数化测试。
- [Surefire 测试发现规则](https://maven.apache.org/surefire/maven-surefire-plugin/examples/inclusion-exclusion.html)、[测试跳过规则](https://maven.apache.org/surefire/maven-surefire-plugin/examples/skipping-tests.html)与 [插件参数](https://maven.apache.org/surefire/maven-surefire-plugin/test-mojo.html)：发现、跳过和报告解释。
- [本系列大纲](../Java-教学博客大纲.md)：阶段 0 的验收，以及后续 Web、数据库、全栈和运维目标。
