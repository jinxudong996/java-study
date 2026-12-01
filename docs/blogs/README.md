# 第一阶段文章目录

第一阶段对应大纲的第 04～10 篇，交付单用户、单进程顺序操作的命令行笔记管理器。沿用前端开发经验理解问题，逐步建立独立 Java 编码、调试、测试和失败处理能力，再进入 HTTP、SQL 与 Spring Boot。

路线仍按 [Java 教学博客大纲](../Java-教学博客大纲.md) 的 B 推进。中级 Java、全栈交付与运维是后续整条路线的目标，M1 是其中的语言与小程序检查点。

| 篇目 | 文章 | 实战增量 |
|---|---|---|
| 04 | [从 TypeScript 对象到 Java 领域模型](./04-从TypeScript对象到Java领域模型.md) | Note、输入约束、引用与不可变修改 |
| 05 | [接口、组合与泛型](./05-接口组合与泛型-让业务不依赖存储实现.md) | 仓库契约、Service、手工组装、测试替身与 Page |
| 06 | [List、Map、Set](./06-List-Map-Set-笔记查询去重和排序.md) | CRUD、重复 ID、搜索、排序、快照与菜单集合题 |
| 07 | [异常与资源处理边界](./07-异常不是打印日志-建立失败与资源处理边界.md) | 错误分类、原因链、资源关闭与 CLI 退出码 |
| 08 | [字符串、日期与数值](./08-字符串日期与数值-业务数据如何表达.md) | Unicode、时区、溢出、财季与比率 |
| 09 | [Lambda 与 Stream](./09-Lambda与Stream-可读性优先的集合处理.md) | 循环对照、日期统计、重复键、惰性与副作用 |
| 10 | [从内存到文件](./10-从内存到文件-笔记数据的保存与恢复.md) | JSON、文件替换、CLI、重启恢复与故障注入 |

前置文章：[01 学习路线](./01-前端开发者转Java-四个项目如何组成学习路线.md)、[02 开发环境](./02-JDK-Maven-IDEA-建立可重复的Java开发环境.md)、[03 JUnit 与可信基线](./03-从跑过一次到可信基线-JUnit与项目验收.md)。

## 配套代码与阅读顺序

[M1 工程](../../java-learning/labs/M1-notes-cli/pom.xml) 保留第 10 篇结束时的参考实现。[prepare_chapter.py](../../java-learning/labs/M1-notes-cli/tools/prepare_chapter.py) 导出各篇累计到当时的代码与测试，物理隔离后续文件；不是仅靠 `-Dtest` 跳过后续测试。

例如准备第 06 篇：

```bash
cd /Users/00572507/Desktop/project/RAGNexus-main/java/java-learning
python3 labs/M1-notes-cli/tools/prepare_chapter.py 06
cd work/M1/chapter-06
mvn -B test
```

工具只需要 Python 3 标准库。目标目录已存在时拒绝写入；再次对照可增加 `--output work/M1/chapter-06-reference-2`。各目录是独立的累计参考版本，导出下一篇不会自动迁移你上一篇的修改。自己的练习另存副本，按本篇新增文件补上功能；先阅读契约和测试、写自己的实现，再打开参考源码。

| 篇目 | 本篇加入或调整的代码 | 本篇加入的测试 | 实测累计用例 |
|---|---|---|---|
| 04 | TitlePolicy、Note、NoteInput、DictionaryInput | NoteTest、DictionaryInputTest | 9 |
| 05 | 仓库、Service、Page、TypedFields；Service 暂无 search | RepositoryTest、TypedFieldsTest | 17 |
| 06 | 只有循环搜索的 NoteQueries、MenuTree；Service 委托循环版 | LoopNoteQueriesTest、CollectionContractsTest、MenuTreeTest | 25 |
| 07 | 沿用前篇实现，验证失败与资源关闭 | FailureBoundaryTest | 27 |
| 08 | DataFormats；尚无日期统计和文件仓库 | DataFormatsTest | 35 |
| 09 | 加入 Stream 搜索、循环 / Stream 日期统计、ReportTotals | NoteQueriesTest、ReportTotalsTest | 45 |
| 10 | 文件仓库、App、Jackson、可执行 JAR 与 Failsafe | FileNoteRepositoryTest、AppTest、PackagedCliIT | 58 |

每篇目录包含此前全部测试；第 04～09 篇使用 `mvn -B test`，第 10 篇使用 `mvn -B clean verify`。后者还会在打包后用 Failsafe 启动真实 JAR，报告位于 `target/failsafe-reports/`。

IWW I1 练习穿插在 04、05、06、08、09，源码入口见 [阅读映射](../IWW-仓库阅读与学习映射.md)。每题提供输入、预期、可运行测试和对照实现：字典模型、泛型与反射、菜单树、固定时钟与批次日期、金额分组。先用合成数据完成小题，再记录企业代码的入口、实际行为与差异；全部练习不连接企业服务。

## 验证记录

2026-11-25 使用 JDK 21.0.2、Maven 3.9.16，以及 POM 中固定的依赖与插件版本，完整执行 `clean verify`。17 个生产源码文件、14 个测试源码文件编译成功；Surefire 的 57 个用例和 Failsafe 的 1 个真实 JAR 用例全部通过，失败、错误、跳过均为 0。

另将第 04～10 篇逐一导出到新目录并构建，全部成功；累计用例数见上表，不能把各篇的累计数字再相加当作不同用例。导出时的已有目录保护、后续代码隔离、文章本地链接与 JSON 示例也已检查。

结果见 [Maven 验证记录](../../java-learning/evidence/M1/maven-validation.txt)、[逐类结果与源码指纹](../../java-learning/evidence/M1/maven-validation.json)，各篇构建原始输出保存在 `java-learning/evidence/M1/chapter-builds/`。本次用 `-Dmaven.repo.local=/private/tmp/java-m1-maven-repository` 隔离依赖缓存；逐篇复验使用该缓存离线执行，读者可使用自己的正常 Maven 缓存。

首轮的 [CLI 记录](../../java-learning/evidence/M1/cli-validation.txt) 与 [边界实验记录](../../java-learning/evidence/M1/boundary-validation.txt) 保留为历史证据，当前验收以 Maven 记录为准。IWW 原仓库的实际阅读与独立作业仍需由学习者完成；这里通过的是合成数据小题与笔记程序。
