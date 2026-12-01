# 06｜List、Map、Set：笔记查询、去重和排序

> 系列：Java 独立编码、全栈交付与运维进阶 · 阶段 1
>
> 前置：完成第 04、05 篇，已有 Note、NoteService 与仓库契约。
>
> 本篇交付：内存 CRUD、关键词搜索、确定排序，以及集合边界实验。建议安排 3～4 小时。
>
> 内容性质：独立教学实现；IWW I1 对照菜单树的索引、顺序和输入副作用。

上一篇把业务与存储分开了，但仓库里的数据应该怎么组织，还没有解释。用一个 List 当然能存下所有笔记；等到按 ID 修改、拒绝重复标识、按更新时间查询时，集合选择才开始影响实现。

本篇继续同一个笔记程序。先把需求变成集合操作，再实现查询和排序。重点是能解释选择，并用反例发现错误。

## 1. 先确定查找、唯一性与顺序

沿用第 05 篇的契约，新增搜索规则：

| 需求 | 本篇约定 | 对应结构 |
|---|---|---|
| 按 ID 打开笔记 | 找到一条或明确不存在 | Map 的键 |
| 新增 | 相同 ID 拒绝，原笔记保留 | Map 唯一键检查 |
| 展示多条笔记 | 返回列表快照 | List |
| 搜索 | 标题或正文包含关键词，忽略大小写 | 遍历并过滤 |
| 空关键词 | 去首尾空白后为空时，返回全部 | 明确产品行为 |
| 排序 | 更新时间降序，同时间按 ID 字符串升序 | Comparator |
| 临时去重 | 同一标识只处理一次 | Set |

关键词为 null 时拒绝。大小写转换使用 `Locale.ROOT`，让结果不依赖机器默认语言；这是一份简单的搜索契约，还没有中文分词或完整的国际化匹配能力。

List 可以有重复元素，也保留元素顺序；Map 的键不能重复；Set 表达唯一性。它们是接口，具体实现才决定额外的顺序和性能特征。不要把 JavaScript 普通对象的所有行为直接套到 Java Map 上。

## 2. 用 Map 实现内存仓库

配套 [InMemoryNoteRepository](../../java-learning/labs/M1-notes-cli/src/main/java/dev/javalearning/notes/InMemoryNoteRepository.java) 使用：

```java
private final Map<UUID, Note> notes = new LinkedHashMap<>();
```

UUID 不可变，适合做键。LinkedHashMap 默认保留插入顺序，便于观察和生成文件快照；业务展示顺序仍由查询明确指定。

新增的关键不在于调用 put，而在于发现重复：

```java
@Override
public void insert(Note note) {
    if (notes.putIfAbsent(note.id(), note) != null) {
        throw new NotesException(NotesException.Code.DUPLICATE_ID,
                "duplicate note: " + note.id());
    }
}
```

如果直接 `put`，第二次新增会覆盖第一条，仓库就偷偷变成了 upsert。更新同样需要先检查存在；删除根据 remove 的返回值报告不存在。这里不会保存 null 值，所以可以用返回 null 判断未找到。

哈希集合在哈希分布合理时，按键查询通常有接近常数时间的直觉；List 按条件查找一般需要逐个比较。这个选择足以支撑小程序，不需要提前背哈希表扩容源码。内存仓库当前只用于单线程，不能因为方法名包含 putIfAbsent，就推断整个实现已经线程安全。

### 2.1 返回列表时保留仓库边界

```java
@Override
public List<Note> findAll() {
    return List.copyOf(notes.values());
}
```

这样拿到的是不可修改的列表快照。调用方不能 clear 掉仓库；仓库后续新增，也不会自动进入旧快照。这里复制列表结构，Note 的不可变性负责保护元素状态。第 04 篇的设计开始发挥作用。

## 3. 实战一：先证明 CRUD 没有偷偷覆盖

先导出本篇工程。本篇只加入循环版 NoteQueries，测试不会引用第 09 篇的 Stream 方法：

```bash
cd /Users/00572507/Desktop/project/RAGNexus-main/java/java-learning
python3 labs/M1-notes-cli/tools/prepare_chapter.py 06
cd work/M1/chapter-06
mvn -B -Dtest=RepositoryTest test
```

自己实现前，先写以下断言。固定 ID 和时间的准备方式沿用 NoteTest：

```java
var repository = new InMemoryNoteRepository(List.of(original));
NotesException failure = assertThrows(NotesException.class,
        () -> repository.insert(original.withChanges("SQL", "", now)));

assertEquals(NotesException.Code.DUPLICATE_ID, failure.code());
assertEquals("Java", repository.findById(original.id()).orElseThrow().title());
assertThrows(UnsupportedOperationException.class,
        () -> repository.findAll().clear());
```

再依次验证创建、更新、查询、删除，以及重复删除。断点放在 putIfAbsent 和 remove：观察返回值，再判断为什么应该成功或失败。只有“代码走到这里了”的截图不足以解释行为。

## 4. equals 与 hashCode 决定怎样去重

我们的 Note 没有重写 equals，因此两个字段相同的 Note 实例，默认仍按对象身份比较。不能写 `new HashSet<Note>(notes)` 就认定已经按 ID 去重。

如果任务是“每个 ID 处理一次”，直接表达这个规则：

```java
Set<UUID> seen = new HashSet<>();
List<Note> unique = new ArrayList<>();
for (Note note : source) {
    if (seen.add(note.id())) {
        unique.add(note);
    }
}
```

此处保留首次出现的对象。这是批量读取练习的独立规则；仓库新增仍然拒绝重复 ID，不能用这段代码悄悄忽略新增冲突。

自定义类型放进 HashSet 或作为 Map 的键时，要同时理解 equals 与 hashCode：相等对象必须有相同哈希值；相同哈希值并不保证对象相等。

做一个反例实验：定义一个带可变整数 `code` 的 Key，让 equals 和 hashCode 都依赖 code。把它加入 HashSet 后，将 code 从 1 改为 2，再执行 contains；用这样的确定值观察哈希定位变化。把 code 改为不可变组件后重试，并记录差异。[CollectionContractsTest](../../java-learning/labs/M1-notes-cli/src/test/java/dev/javalearning/notes/CollectionContractsTest.java) 同时验证按 ID 去重与仓库快照。record 可以生成相等性方法，但组件如果引用可变对象，风险仍然存在。

## 5. 实战二：先用循环完成搜索和排序

[NoteQueries](../../java-learning/labs/M1-notes-cli/src/main/java/dev/javalearning/notes/NoteQueries.java) 提供循环和 Stream 两版。本篇先实现循环：

```java
String key = keyword.strip().toLowerCase(Locale.ROOT);
List<Note> result = new ArrayList<>();
for (Note note : source) {
    if (note.title().toLowerCase(Locale.ROOT).contains(key)
            || note.content().toLowerCase(Locale.ROOT).contains(key)) {
        result.add(note);
    }
}
result.sort(RECENT_FIRST);
return List.copyOf(result);
```

进入这段代码前拒绝 null。不要直接对 source 排序：它可能来自 List.of，也可能是调用者要保留原顺序的数据。

排序器可以单独定义：

```java
public static final Comparator<Note> RECENT_FIRST =
        Comparator.comparing(Note::updatedAt).reversed()
                .thenComparing(note -> note.id().toString());
```

方法引用先读成“从 Note 取更新时间”。第 09 篇再展开函数式接口。注意 reversed 放在更新时间比较之后；如果把整个比较器最后反转，ID 的方向也会跟着变。

稳定排序只保证相等比较结果保持原有相对顺序。若输入顺序来自不保证顺序的来源，单靠稳定排序仍不能获得确定输出。本篇增加 ID 次级排序；它只是固定并列项顺序，不能用 UUID 的字面顺序推断创建先后。

用三条合成笔记验证：

1. A、B 更新时间相同，ID 分别以 001、002 结尾，输入先 B 后 A。
2. C 比 A 晚更新一秒，即使 ID 更大，也应排第一。
3. 搜索结果应为 C、A、B，原输入顺序保持不变。

继续测试只命中正文、无结果、空列表、空关键词和 null。运行 `mvn -B -Dtest=LoopNoteQueriesTest,CollectionContractsTest test`，然后故意去掉次级排序，观察同时间用例能否发现变化。本篇测试只调用 searchLoop，不需要提前实现 searchStream 或日期统计。

## 6. 遍历时修改集合，需要单独的契约

不要在增强 for 中调用原列表的 remove 来删除当前元素。对 ArrayList 这样的集合，结构修改可能触发 ConcurrentModificationException；fail-fast 检查也不能当并发安全机制。

若需求明确允许原地修改，可使用 `removeIf` 或迭代器的 remove。若要保留调用方输入，先复制列表，再在副本上处理。本篇搜索选择后者，因此能够接受不可修改的输入。

## 7. IWW I1：把集合选择读回菜单树

打开 IWW `AuthConvert.buildMenuTree`，入口见 [阅读映射](../IWW-仓库阅读与学习映射.md)。当前方法先对传入 menuList 移除按钮并排序，再用 LinkedHashMap 建立 ID 索引，连接父子关系，最后返回根节点。

用合成菜单做同类小题，不依赖企业类。可以从下面的输入模型开始：

```java
record Menu(long id, long parentId, int sort, boolean button) { }
record Node(long id, List<Node> children) { }
```

自己实现 `List<Node> build(List<Menu> input)`，按“检查重复 ID → 复制输入 → 过滤按钮 → 按 sort、id 排序 → 建立索引 → 连接父子”处理。教学题规定 ID 为正数、根父 ID 为 0，重复 ID 和缺父节点明确拒绝；不要求扩展成通用图处理器。

先用下面的数据写预期。每行表示 id、parentId、sort、button：

```text
30,  0, 2, false
22, 10, 1, false
10,  0, 1, false
21, 10, 1, false
99, 10, 0, true
```

根节点预期顺序为 10、30；10 的孩子为 21、22；按钮 99 不出现。输入使用 List.of，构建后与调用前完全相同。输出节点及其 children 使用不可修改快照。

再补边界：20 的父 ID 为 999 时拒绝；同一 ID 出现两次，即使其中一个是按钮，也拒绝；非按钮引用被过滤的按钮父节点时拒绝。空输入返回空列表。自引用和互相引用要报告非法输入，避免静默丢掉没有根的节点。

[MenuTreeTest](../../java-learning/labs/M1-notes-cli/src/test/java/dev/javalearning/notes/MenuTreeTest.java) 给出了以上断言，[MenuTree](../../java-learning/labs/M1-notes-cli/src/main/java/dev/javalearning/notes/practice/MenuTree.java) 是只用循环和集合的参考答案。先实现正常树，再逐条加失败路径。运行 `mvn -B -Dtest=MenuTreeTest test`，最后把本篇全部检查交给 `mvn -B test`。

再比较原方法：它会修改输入；重复键使用 put，存在覆盖行为；找不到父节点时记日志后跳过挂接。把这些写成“当前快照行为”，不要未经调用链验证就断言线上一定发生问题。我们的题目选择更严格的输入契约，是为了暴露集合边界。

## 8. 关闭参考实现后的验收

重新实现新增、修改、删除、按 ID 查询和搜索，再解释三个选择：为什么按 ID 用 Map，为什么返回 List 快照，为什么同时间还要有第二个排序键。

本篇可以暂停的条件是：重复标识不覆盖数据，查询顺序确定，外部不能借结果修改仓库，并且你能独立写出主要功能。下一篇会把这些失败放进一致的异常与资源处理边界。

上一篇：[05｜接口、组合与泛型](./05-接口组合与泛型-让业务不依赖存储实现.md)。

下一篇：[07｜失败与资源处理边界](./07-异常不是打印日志-建立失败与资源处理边界.md)。

参考：[Java 集合框架](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/package-summary.html)、[系列大纲](../Java-教学博客大纲.md)。
