# 09｜Lambda 与 Stream：可读性优先的集合处理

> 系列：Java 独立编码、全栈交付与运维进阶 · 阶段 1
>
> 前置：完成第 06～08 篇，已经明确搜索、排序、时区与空值规则。
>
> 本篇交付：循环与 Stream 两版搜索、按业务日期分组计数，以及执行与副作用实验。建议安排 3～4 小时。
>
> 内容性质：独立教学实现；IWW I1 对照菜单转换和报表的分组、排序与重复键。

第 06 篇的搜索已经能用循环完成。现在把它改写成 Stream，价值不在于少写几行，而在于能否更清楚地表达“过滤什么、按什么排序、返回什么”。

如果改写之后看不出失败发生在哪里，或者必须往外部集合塞结果才能工作，循环可能更适合。两种实现都要遵守同一份契约。

## 1. Lambda 是带类型约束的行为

第 05 篇已经用过 `Supplier<UUID>`，它表示没有参数、返回 UUID 的动作。Lambda 的目标类型是函数式接口，即只有一个抽象方法的接口。

```java
Supplier<UUID> ids = UUID::randomUUID;
Predicate<Note> hasContent = note -> !note.content().isEmpty();
Function<Note, String> title = Note::title;
Consumer<Note> print = note -> System.out.println(note.title());
```

依次读成“生成 ID”“判断是否有正文”“取标题”“消费一条笔记”。方法引用是适合现有方法签名时的简写，不代表这个方法已经执行。

与 TypeScript 函数参数相比，Java Lambda 需要符合目标接口的方法签名；同一段外观相似的表达式，也受具体参数和返回类型约束。

### 1.1 捕获变量不等于冻结对象

```java
String keyword = "java";
Predicate<Note> matches = note -> note.title().contains(keyword);
// 编译反例：keyword 被捕获后不能再重新赋值。
// keyword = "sql";
```

捕获的局部变量需要 final 或实际上不再赋值。但如果捕获的是一个 ArrayList，仍然可以修改其中元素。这个限制不会自动带来不可变性或线程安全。

## 2. 实战一：给搜索换一种表达

先保留 searchLoop，把同一份 key 和 matches 规则用于 Stream 版本：

```java
public static List<Note> searchStream(List<Note> source, String keyword) {
    String key = key(keyword);
    return source.stream()
            .filter(note -> matches(note, key))
            .sorted(RECENT_FIRST)
            .toList();
}
```

完整实现见 [NoteQueries](../../java-learning/labs/M1-notes-cli/src/main/java/dev/javalearning/notes/NoteQueries.java)。key 方法负责 null、空白和大小写，matches 匹配标题或正文，排序器沿用第 06 篇。当前 Java 21 的 Stream.toList 返回不可修改列表。

不要顺手改变规则：如果循环匹配正文，Stream 只匹配标题，测试通过与否就取决于样本是否碰巧遗漏正文场景。

准备三条笔记，其中一条只在正文包含 JAVA，两条更新时间相同。断言预期 ID 顺序，再比较两个实现：

```java
assertEquals(expectedIds,
        NoteQueries.searchStream(source, " java ").stream()
                .map(Note::id).toList());
assertEquals(NoteQueries.searchLoop(source, " java "),
        NoteQueries.searchStream(source, " java "));
```

这里两版都返回同一批源 Note 的引用，因此列表 equals 可以直接比较。若两版各自创建新 Note，则要明确比较 ID 或字段，不能忘记 Note 当前使用对象身份相等。

一致性断言之外还要有独立的预期结果，否则两版共享一个错误的 matches，也可能一起通过。继续覆盖空列表、空关键词、null、无命中和输入顺序保持。

## 3. Stream 的惰性与一次消费

集合存储元素，Stream 描述处理管道。filter、map 等中间操作通常在终端操作开始后才执行；终端操作会消费这个流。见 [Stream 官方 API](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/stream/Stream.html)。

```java
var stream = source.stream().filter(note -> !note.content().isEmpty());
List<Note> result = stream.toList();
assertThrows(IllegalStateException.class, stream::count);
```

需要再次处理时，从集合重新创建流，不复用已经消费的流对象。

### 3.1 实战二：不要把日志当业务动作

在 filter 中临时打印笔记标题，在创建管道后打断点，再调用 toList，观察何时开始筛选。然后删除调试输出，恢复纯判断。

不要把“更新数据库”“累加外部状态”放在 peek 里并依赖它必定执行。某些终端操作允许优化跳过不影响结果的处理，例如可直接确定数量的 count。必须执行的业务动作应有明确入口和失败处理，不借用观察管道表达。

同样不要在流处理中删除原 source 的元素。搜索只读输入，排序和收集产生输出；这个边界与循环版一致。

## 4. 实战三：按业务日期分组计数

新需求是“按指定时区的创建日期统计笔记数量”。第 08 篇已经证明，同一 Instant 在 UTC 和上海可能属于不同日期，因此 zone 必须是参数。

先用循环完成：

```java
Map<LocalDate, Long> result = new LinkedHashMap<>();
for (Note note : source) {
    LocalDate date = note.createdAt().atZone(zone).toLocalDate();
    result.merge(date, 1L, Long::sum);
}
return result;
```

merge 在键不存在时放入 1，已存在时累加。接着写 Stream 版本：

```java
return source.stream().collect(Collectors.groupingBy(
        note -> note.createdAt().atZone(zone).toLocalDate(),
        LinkedHashMap::new,
        Collectors.counting()));
```

LinkedHashMap 表达按首次遇到的日期保留顺序，当前使用顺序流。它没有自动按日期大小排序；若界面需要日历顺序，要显式排序或选择 TreeMap。

测试时至少准备上海午夜前后两条笔记，再分别传上海和 UTC 时区，独立写出预期计数。空输入应返回空 Map。比较两个实现的 Map 内容；若还要验证迭代顺序，再比较 `new ArrayList<>(result.keySet())`，因为 Map.equals 本身不比较顺序。

把边界固定成以下两个创建时间，不依赖测试机器的当前日期：

| 创建时间 | 上海日期 | UTC 日期 |
|---|---|---|
| 2026-11-24T15:59:59Z | 2026-11-24 | 2026-11-24 |
| 2026-11-24T16:00:00Z | 2026-11-25 | 2026-11-24 |

上海预期两个日期各 1 条；UTC 预期 11 月 24 日共 2 条。输入故意先放午夜后的记录，再放午夜前的记录，迭代顺序应为 25 日、24 日。[NoteQueriesTest](../../java-learning/labs/M1-notes-cli/src/test/java/dev/javalearning/notes/NoteQueriesTest.java) 对循环与 Stream 分别断言这些确定结果。若错误地忽略 zone，两版即使一起出错，也会被独立预期发现。

当前需求只有计数。若需要每组完整列表，用 groupingBy 的默认下游收集；若要合计字节数，应选择相应求和方式，不必先保存所有元素再重新遍历。

## 5. toMap 遇到重复键，需要业务决定

下面的代码不是“自动去重”：

```java
source.stream().collect(Collectors.toMap(Note::id, Note::title));
```

两条元素 ID 相同时，无合并函数的 toMap 会报告重复键。加入 `(first, second) -> first` 就变成“保留首次值”，这是一项业务选择，不是为了消除异常可以随便补的参数。

用两条同 ID、不同标题的 Note 做实验，分别验证“拒绝”“保留首次”“保留最后”的结果。笔记仓库依然使用拒绝策略。报表汇总则可能要相加或分组，两者不能共享一个未经说明的“去重工具”。

## 6. Optional 表达可缺失的结果

仓库 findById 返回 Optional，是为了让调用方显式处理未找到；Service.get 用 orElseThrow 转成业务失败。这比返回 null 再等待空指针更清楚。

不需要把 Note 的每个字段都包装成 Optional，参数、DTO 和持久化结构也要各自考虑。对已知必须存在的标题，构造器校验比层层 Optional 更直接。

另做一个小实验：在 orElse 的默认值构造表达式里放断点，再换成 orElseGet 的 Supplier。前者参数表达式会先求值，后者按需调用；昂贵的默认计算需要理解这个差异。

## 7. IWW I1：选择一段能解释的转换

从 `AuthConvert.buildMenuTree` 的父子挂接，以及 `ShareQueryService` 的 groupingBy、toMap 或 Comparator 中各选一处，入口见 [阅读映射](../IWW-仓库阅读与学习映射.md)。

先用三到五条合成数据实现同类分组与排序，再回答：

- 键是什么，重复键要合并、拒绝还是保留一条？
- 空集合、相同排序值、缺失字段分别怎么办？
- 这段处理是否修改输入，是否依赖外部可变状态？

先做一个规模确定的金额分组题，不引入企业数据源。输入按顺序是 B / 1.20、A / 2.30、B / 0.80；要求重复分组相加、保留首次遇到的分组顺序、输入不变，空列表得到空 Map。

```java
record Row(String group, BigDecimal amount) { }
// 自己分别实现两个签名，先写循环，再写 Stream：
// Map<String, BigDecimal> loop(List<Row> rows)
// Map<String, BigDecimal> stream(List<Row> rows)
```

预期 B = 2.00、A = 2.30，键顺序为 B、A。金额是精确十进制求和；当前题目不需要提前舍入。

```java
assertEquals(Map.of("B", new BigDecimal("2.00"),
        "A", new BigDecimal("2.30")), totals);
assertEquals(List.of("B", "A"), new ArrayList<>(totals.keySet()));
```

[ReportTotalsTest](../../java-learning/labs/M1-notes-cli/src/test/java/dev/javalearning/notes/ReportTotalsTest.java) 给出完整输入与两版断言，[ReportTotals](../../java-learning/labs/M1-notes-cli/src/main/java/dev/javalearning/notes/practice/ReportTotals.java) 提供对照实现。完成后再回到原代码，找到实际分组键和合并函数，记录它是累加、保留一条，还是在合并时修改已有对象。小题的规则不替代企业报表口径。

菜单挂接会更新父节点的 children，属于有意的对象图构建。有些步骤保留显式循环，能更容易地表达缺父节点时的决策和断点；不能看到 forEach 就认为它比 for 更高阶。

本阶段使用顺序流。parallelStream 会引入并发、顺序和共享状态问题，不能作为“性能优化”直接替换；线程池与并发在 M5 单独验证。

## 8. 运行与独立验收

导出第 09 篇工程，保留第 06 篇的循环测试，再加入 Stream 对照、日期分组与报表小题；NoteService 的搜索委托也在本篇切换到 Stream：

```bash
cd /Users/00572507/Desktop/project/RAGNexus-main/java/java-learning
python3 labs/M1-notes-cli/tools/prepare_chapter.py 09
cd work/M1/chapter-09
mvn -B test
```

关闭参考实现，用循环和 Stream 各写一遍搜索与日期统计。保留一组独立预期、一组两版对照、一个重复键反例和一次重复消费失败。

能解释每一步的输入输出、执行时机和副作用，就具备了阅读常见函数式业务代码的基础。下一篇把这些结果保存到文件，并验证程序重启与保存失败。

上一篇：[08｜字符串、日期与数值](./08-字符串日期与数值-业务数据如何表达.md)。

下一篇：[10｜笔记数据的保存与恢复](./10-从内存到文件-笔记数据的保存与恢复.md)。

参考：[函数式接口](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/function/package-summary.html)、[Collectors API](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/stream/Collectors.html)、[系列大纲](../Java-教学博客大纲.md)。
