# 04｜从 TypeScript 对象到 Java 领域模型

> 系列：Java 独立编码、全栈交付与运维进阶 · 阶段 1
>
> 前置：完成 M0，能从命令行构建工程、运行 JUnit，并定位一次断言失败。
>
> 本篇交付：Note 模型、输入约束、引用与修改实验。建议安排 2～3 小时。
>
> 内容性质：独立教学实现；IWW I1 为企业源码阅读与同类小题，使用合成数据。

上一篇，我们证明标题规则可以被自动验证。现在把它放进一个真正的业务对象：笔记有标识、标题、正文和时间，用户可以修改内容，但不能顺便把标识改掉。

前端写表单时，通常先定义一个 TypeScript interface，再把接口数据填进去。Java 中也需要描述结构，但光有五个字段还不够。我们还需要决定：谁能创建合法对象，哪些状态允许改变，以及失败时会不会留下半个修改结果。

## 1. 从一次修改需求确定模型边界

本阶段围绕一个单用户、单进程的笔记管理器展开。第 10 篇完成命令行和文件保存；当前先把对象写对。用户、登录、数据库和 HTTP 留给后面的阶段。

先把需求写成可以断言的规则：

| 字段或操作 | 本阶段契约 |
|---|---|
| ID | 使用 UUID；创建后不变；不同笔记不能共用标识 |
| 标题 | 沿用 M0：去首尾 Java 空白，拒绝 null、空白和超过 20 个码点 |
| 正文 | 允许空字符串，拒绝 null；保留空格、换行和大小写 |
| 创建时间 | 使用 Instant；修改时保留 |
| 更新时间 | 使用 Instant；不能早于创建时间 |
| 修改 | 产生新的合法 Note；原对象保持原值 |

“不超过 20 个码点”是练习的明确产品规则。它不等同于用户视觉上的 20 个字符，例如组合 emoji 可能包含多个码点。第 08 篇再展开长度和编码差异。

ID 唯一性涉及多条笔记，放到仓库检查；一个对象自身合法，由构造器保证。先区分这两层，后面就不容易把所有校验都塞进一个工具类。

## 2. 沿用学习目录，建立 M1 工程

M0 保留为基线，M1 使用独立目录：

```text
java-learning/labs/M1-notes-cli/
├── pom.xml
├── src/main/java/dev/javalearning/notes/
│   ├── TitlePolicy.java
│   ├── Note.java
│   └── NoteInput.java
└── src/test/java/dev/javalearning/notes/
    └── NoteTest.java
```

先导出只包含本篇内容的独立工程：

```bash
cd /Users/00572507/Desktop/project/RAGNexus-main/java
export JAVA_LEARNING_ROOT="$PWD/java-learning"
python3 "$JAVA_LEARNING_ROOT/labs/M1-notes-cli/tools/prepare_chapter.py" 04
cd "$JAVA_LEARNING_ROOT/work/M1/chapter-04"
```

配套目录保留第 10 篇完成后的参考实现；工具会按文件清单导出本篇及前置篇目的代码和测试，本篇还包括后面的 DictionaryInput 小题。它只复制文件，不安装 Python 依赖，也不替你运行 Java。目标目录已存在时会停止，避免覆盖自己的修改；重新对照时可用 `--output` 指定一个新目录。

导出的 POM 延续 Java 21、JUnit 5.11.4、Surefire 3.5.2；Jackson 与可执行 JAR 的插件到第 10 篇才加入。`TitlePolicy` 按 M0 原规则放进 `dev.javalearning.notes` 包，不让 M1 依赖 M0 的构建产物。

先阅读契约和测试，在自己的练习副本中实现，再对照导出的参考版本。每篇的文件与测试清单统一列在 [阶段目录](./README.md)。注意 `-Dtest` 只选择执行哪些测试，Maven 仍会编译整个测试目录；真正避免后续依赖的是按篇导出的工程。

## 3. 用构造器建立合法对象

先观察一个容易出现的问题：

```java
// 反例：任何调用者都能绕过标题规则。
class LooseNote {
    public String title;
}
```

如果调用方可以执行 `note.title = ""`，就只能要求每个调用方都记得校验。随着 CLI、文件加载、HTTP 等入口增加，这个约定会越来越脆弱。

我们的实现把字段设为私有，并在创建时验证：

```java
package dev.javalearning.notes;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class Note {
    private final UUID id;
    private final String title;
    private final String content;
    private final Instant createdAt;
    private final Instant updatedAt;

    public Note(UUID id, String title, String content,
                Instant createdAt, Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.title = new TitlePolicy().normalize(title);
        this.content = Objects.requireNonNull(content, "content");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
        if (updatedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("updatedAt precedes createdAt");
        }
    }

    public Note withChanges(String title, String content, Instant now) {
        return new Note(id, title, content, createdAt, now);
    }

    public UUID id() { return id; }
    public String title() { return title; }
    public String content() { return content; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
}
```

`private` 限制直接访问；`final` 字段只能在初始化时赋值；`final class` 避免子类改变这里约定的对象行为。这个类引用的 String、UUID 和 Instant 都不可变，因此调用者拿到它们后也无法修改内部状态。

如果把字段换成 `final List<String>`，结论就不同：final 限制引用重新赋值，列表里的元素仍可能改变。届时还要做防御性复制，不能只数 final 的个数判断不可变性。

`TitlePolicy.MAX_CODE_POINTS` 属于类，适合声明为 `static final` 常量。每条笔记的标题属于实例，不应写成 static；否则所有笔记共享同一个标题槽位。

### 3.1 为什么修改返回一个新对象

不可变对象让修改更容易推理：

```text
旧 Note → 校验新标题和正文 → 创建新 Note → 交给仓库替换
```

校验失败时，新对象创建失败，旧对象仍然有效。当前 `withChanges` 不负责保存；“创建了新对象”和“修改已经持久化”是两件事，第 05、10 篇会把这条链补上。

这不是要求所有业务对象都不可变。可变实体同样可以通过行为方法封装校验。本阶段选择不可变版本，是为了把对象别名、查询结果和文件提交的影响范围收小。

## 4. 实战一：先写修改行为的断言

在 `NoteTest` 中准备固定 ID 和时间，不依赖随机值或当前时间：

```java
Instant now = Instant.parse("2026-11-25T02:00:00Z");
UUID id = UUID.fromString("00000000-0000-0000-0000-000000000001");
Note original = new Note(id, " Java ", "正文", now, now);
Note alias = original;
Note changed = original.withChanges("SQL", "新正文", now.plusSeconds(1));

assertSame(original, alias);
assertNotSame(original, changed);
assertEquals("Java", alias.title());
assertEquals("SQL", changed.title());
assertEquals(id, changed.id());
assertEquals(now, changed.createdAt());
```

再补两条失败用例：

```java
assertThrows(IllegalArgumentException.class,
        () -> original.withChanges("  ", "正文", now));
assertEquals("Java", original.title());
```

第一条证明错误能被观察，第二条证明失败没有损坏旧状态。只断言“抛了异常”，还不足以覆盖业务结果。

运行：

```bash
mvn -B -Dtest=NoteTest test
```

完整 [NoteTest](../../java-learning/labs/M1-notes-cli/src/test/java/dev/javalearning/notes/NoteTest.java) 还包含空值、emoji 和时间反例。自己的实现可以有不同的方法划分，但应满足同一份契约。

## 5. 实战二：用断点证明引用按值传递

Java 调用方法时复制参数值。参数是对象引用时，复制的值仍然指向同一个对象；重新给参数赋值，只改变方法里的局部变量。[Java 官方教程](https://docs.oracle.com/javase/tutorial/java/javaOO/arguments.html) 对这两种操作作了区分。

用一个可变列表把差别显现出来：

```java
static void appendThenReassign(List<String> target) {
    target.add("Java");
    target = new ArrayList<>();
    target.add("SQL");
}

List<String> source = new ArrayList<>();
appendThenReassign(source);
assertEquals(List.of("Java"), source);
```

在三个语句前分别打断点，记录 `source` 和 `target` 指向哪个列表。第一步修改共享列表；第二步只把局部参数指向新列表；第三步添加的 SQL 不会进入 source。

然后把方法参数改成 Note，执行 `target = target.withChanges(...)`。方法返回后，调用者的引用仍指向旧对象。要让调用者获得新 Note，需要返回它并显式接收。

这与 JS 对象的别名现象有相似之处，但不能由此把 Java 说成“对象按引用传参”。

## 6. 输入、领域对象与输出为什么分开

本阶段输入只需要标题和正文：

```java
public record NoteInput(String title, String content) { }
```

ID 和创建时间由程序产生，不交给输入方任意指定。这里 record 用来承载一组输入，Note 用来维护完整合法状态。record 自动生成访问器、equals 和 hashCode，但它的组件仍可能引用可变对象；也不会自动替你完成业务校验。[Record 说明](https://docs.oracle.com/en/java/javase/21/language/records.html) 给出了其生成成员与构造器规则。

现在返回 Note 足以满足本地单用户练习。进入 Web 阶段，如果输出需要隐藏字段、增加展示数据或保持接口兼容，再定义响应对象。不要为尚不存在的调用者提前堆出所有 DTO，也不要默认数据库字段都适合直接公开。

### 6.1 IWW I1：从字典对象检查职责

对照 [IWW 阅读映射](../IWW-仓库阅读与学习映射.md) 中的 `DictTypeDO`、`DictTypeSaveReqVO` 和字典响应 VO。以记录中的快照为基准；本机切换提交后，先重新核对文件。

先自己回答，再打开源码：

1. 数据库表名、主键和删除时间属于哪种对象？
2. 用户创建字典时，应不应该提交删除时间？
3. ReqVO 上有校验注解，是否意味着任意一次普通 Java 方法调用都会自动校验？
4. Lombok 生成 setter 后，是否仍能保证所有赋值经过领域规则？

源码中的 DO 包含表映射，ReqVO 承担接口输入约束；这些责任和我们的小 Note 并不完全相同。校验注解需要实际校验入口配合，不能只凭注解存在判断验证已经执行。

动手写一个没有 Lombok 的 `DictionaryInput`，只包含名称和类型，不带主键、删除时间和数据库注解。本题约定两个字段都必填，去首尾 Java 空白，非法输入抛 IllegalArgumentException。

| 输入 name / type | 预期 |
|---|---|
| `" 优先级 "` / `" note_priority "` | 得到 `"优先级"` / `"note_priority"` |
| `null` / `"note_priority"` | 拒绝 |
| `" \t"` / `"note_priority"` | 拒绝 |
| `"优先级"` / `null` 或 `""` | 拒绝 |

测试骨架可以先写成：

```java
DictionaryInput input = new DictionaryInput(" 优先级 ", " note_priority ");
assertEquals("优先级", input.name());
assertEquals("note_priority", input.type());
assertThrows(IllegalArgumentException.class,
        () -> new DictionaryInput(" \t", "note_priority"));
```

[DictionaryInputTest](../../java-learning/labs/M1-notes-cli/src/test/java/dev/javalearning/notes/DictionaryInputTest.java) 给出完整用例，[参考模型](../../java-learning/labs/M1-notes-cli/src/main/java/dev/javalearning/notes/practice/DictionaryInput.java) 位于 practice 包。自己实现后运行 `mvn -B -Dtest=DictionaryInputTest test`，再去源码找到 DO 的表映射、输入 VO 的约束与输出 VO 的字段，分别记录责任和差异。这里不复制企业类，也不启动 IWW。

## 7. 关闭参考实现后的验收

给自己一条变更需求：“修改正文时保留创建时间，标题非法时整体拒绝。”不查看 Note 源码，独立实现并补测试。

最后执行 `mvn -B test`，本篇工程应运行 NoteTest 与 DictionaryInputTest。保留一份简短记录，写清楚：对象创建入口、别名实验的观察、一次故意失败的断言，以及选择不可变模型的原因。M1 的验收看独立完成行为，文章读完本身不算通过。

本篇完成后，你应能解释从输入到合法 Note 的过程，并指出 ID 唯一性还没有解决。下一篇将引入仓库和业务服务，把“一个对象合法”扩展为“多条笔记按规则协作”。

上一篇：[03｜JUnit 与项目验收](./03-从跑过一次到可信基线-JUnit与项目验收.md)。

下一篇：[05｜接口、组合与泛型](./05-接口组合与泛型-让业务不依赖存储实现.md)。

参考：[系列大纲](../Java-教学博客大纲.md)、[完整 Note](../../java-learning/labs/M1-notes-cli/src/main/java/dev/javalearning/notes/Note.java)。
