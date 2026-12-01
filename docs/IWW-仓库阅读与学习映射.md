# IWW 企业仓库：代码阅读结论与教学穿插映射

> 阅读日期：2026-11-19。
>
> 源码目录：`/Users/00572507/Desktop/java`，项目自述名称 `iww-portal-service`；它与本文所在的教学文档目录是两个独立目录。
>
> 本轮源码快照：`e99bcf74a4ccdfc8c03e51e9afa25f028c92d630`；读取时 `git status --short` 为空。
>
> 范围：扫描模块与文件分布，阅读构建、启动、典型业务调用链、测试基类和关键框架配置；没有逐行审计全仓库，没有构建、连接业务环境、运行数据库脚本或执行测试。
>
> 定位：用户明确要求必学的企业存量仓库，穿插在原 88 篇中。原教程仍围绕中级 Java、全栈交付与运维，独立教学实现使用自建数据和环境。

## 1. 对这个项目的总体判断

这是基于 ruoyi-vue-pro 二次开发的管理后台与经营看板后端。它适合练习“接手已有系统”：找到模块入口，追踪框架封装，理解身份、查询、缓存、导出和配置之间的关系，再为已有行为建立测试与维护方案。

仅按技术栈列表学习，会漏掉本仓库最有价值的内容。例如，`@DS("cdp")` 与 MySQL 方言需要一起看；报表的月份、财年和最新数据日期需要一起确认；异步方法提交成功不代表导出完成；出现缓存读取失败和数据库读取失败时，页面应表达不同状态。

本轮静态文件扫描识别到约 2150 个 Java 文件，包含源码、测试及 `package-info.java`。因此后续采用“选定调用链 → 阅读封装 → 设计反例 → 最小验证”的方式，不要求先通读所有类。

## 2. 模块结构与真实构建边界

```mermaid
flowchart TD
    A[根聚合 POM] --> B[iww-dependencies：BOM]
    A --> C[iww-framework：17 个子模块]
    A --> D[system / infra / report / cdp]
    D --> E[api：接口、DTO、枚举]
    D --> F[biz：Controller、Service、DAL]
    B -.版本管理.-> C
    B -.版本管理.-> D
    G[iww-server 启动模块] --> F
    F --> C
```

根 POM 聚合七个一级模块；`iww-server/pom.xml` 实际依赖 system、infra、report、cdp 四个业务 biz 模块，最终由一个 Spring Boot 应用启动。`api`／`biz` 分模块不等于已经拆成多个服务，接口命名也不能证明调用经过网络。

`iww-framework` 把通用组件拆成 `core` 与 `config`，通过 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册自动配置。理解“加入依赖、读取注册文件、判断条件、创建 Bean”比背所有 Starter 名称更有用。

根 POM 还配置 Lombok、MapStruct、Boot configuration processor 的注解处理器、`-parameters`、`${revision}` 与 flatten 插件。它们是实际构建链的一部分：类型生成、参数名、模块版本发布都可能影响运行。原仓库与教学工程的 POM 分别维护，不能直接合并。

## 3. 本轮确认的版本与环境边界

| 项目 | 源码或配置中确认的情况 | 学习时要验证什么 |
|---|---|---|
| 编译 | Java 17，根 POM 使用 source／target | 编译器实际版本、字节码和标准库 API 范围；与 `release` 的差别 |
| Spring Boot | 3.4.5 | 按该快照学习，不自动替换成新练习采用的 Boot 版本 |
| MyBatis 系列 | MyBatis 3.5.19、MyBatis Plus 3.5.10.1、Dynamic Datasource 4.3.1 | BOM 与最终解析版本、分页和数据权限插件顺序 |
| 对象生成 | MapStruct 1.6.3、Lombok 1.18.36 | 源文件与生成代码分别在哪里，编译处理器是否生效 |
| Redis | Redisson 3.41.0；另有 StringRedisTemplate／RedisTemplate | 业务缓存、Token、身份信息、锁与消息的不同责任 |
| 存储 | 主数据源按 README 为 PostgreSQL；部分 Mapper 使用 MySQL，报表大量使用 MongoTemplate | `master`／`slave`／`cdp` 是命名，不保证复制关系；需按实际配置确认引擎与数据归属 |
| 默认 profile | `application.yml` 指向 `master` | 不能不检查配置就启动；学习用 profile 和模拟数据独立准备 |
| UAT | 源码配置存在 `mock-enable: true` 与管理端点广泛暴露设置 | 学习回归必须检验模拟登录和管理入口的边界，不照搬成公开环境 |
| 容器 | Dockerfile 使用 JRE 21，编译基线为 17 | 二者并不直接矛盾；需要核对实际运行版本、镜像架构和运行参数 |
| 测试 | 根 POM 的 Surefire 管理配置包含排除规则、skipTests 与 skipExec | 有测试源码不等于执行过；覆盖继承配置后检查真实报告和数量 |

这些是静态阅读事实，不是依赖兼容性或运行成功的背书。配置中的账号、口令、业务地址和云签名材料不复制到教学文档。

## 4. 优先阅读的六条调用链

### 4.1 字典 CRUD：先把分层、模型和 SQL 看清楚

```text
DictTypeController
  → DictTypeServiceImpl
  → DictTypeMapper / BaseMapperX / LambdaQueryWrapperX
  → system_dict_type
```

入口涉及 `@Valid`、`CommonResult`、`PageResult`、`@PreAuthorize`；Service 执行名称和类型唯一性检查、对象转换和操作日志；Mapper 负责动态条件、分页与逻辑删除。`DictTypeDO` 还有序列主键和删除时间字段。

应掌握：VO／DO 的不同责任、泛型分页、方法引用、条件构造器、逻辑删除与唯一性、错误码和日志上下文。应用层“先查是否重复，再插入”仍存在竞争窗口，必须结合真实数据库约束和并发实验确认。

原 Service 接收 Controller 的 ReqVO，说明源码的层间耦合也值得分析。学习时先理解已有契约，再讨论是否转换为 Service 参数对象，不把现状直接当成普遍最佳实践。

**穿插篇目**：04～06、12～22、71。

### 4.2 登录与权限：分清 Token、功能权限和数据权限

```text
AuthController.login
  → AdminAuthServiceImpl.authenticate
  → 用户校验 / 外部认证适配
  → OAuth2TokenServiceImpl
  → 数据库 Token + Redis 缓存

后续请求
  → TokenAuthenticationFilter
  → OAuth2TokenApi.checkAccessToken
  → LoginUser / SecurityContext
  → 功能权限与具体业务的数据范围
```

本快照的 Token 生成使用随机 UUID 路径，不能因为有 Bearer Token 就称为 JWT。需要对照无状态签名令牌与服务端状态令牌的撤销、刷新、过期和存储责任。

`AuthConvert` 构建菜单树；`AdminAuthServiceImpl` 组装身份、角色、菜单和权限并缓存。功能权限由方法表达式等机制判断；MyBatis 数据权限插件按配置的规则和表添加 SQL 条件。MongoDB 查询和导出不会自动继承 MyBatis 插件的保护，需要单独追踪授权。

**穿插篇目**：06、23、25、37、69、74、86。企业微信和外部认证先做代码阅读与本地模拟，不以申请企业账号作为入门前提。

### 4.3 CDP 查询：缓存与业务口径一起看

```text
WtxConsumerAssetSummaryController
  → WtxCdpServiceImpl
  → 请求条件规范化
  → getFixedDurationCache
  → @DS("cdp") Mapper + XML
  → 结果对象与页面契约
```

这里能串起泛型、Supplier、TypeReference、日期、渠道／品类互斥规则和两小时缓存。代码用请求序列化结果参与缓存键，数据库异常时可能降级为空集合或空对象。

应设计三个不同用例：真实无数据、Redis 不可用但数据库正常、数据库查询失败。它们不应在业务页面上被混成“数据为零”。此外，最新 `report_date` 是数据批次日期，不一定是服务器今天。

**穿插篇目**：08～09、18～19、25～26、67～69、73、75。

### 4.4 报表查询：MongoDB、时间策略和结果转换

```text
GroupPerformanceServiceImpl / PcGroupServiceImpl
  → ShareQueryService + ShareQueryParam
  → 日期策略 / 条件 / 排序 / 集合选择
  → MongoTemplate
  → VO、排名、比率与页面结果
```

`ShareQueryService` 区分自然月、财季、财年和自然年，并组合动态字段、注解映射和排序；`DynamicCollectionHelper` 使用泛型与反射设置辅助字段；部分业务返回多层 Map，需要分析结构稳定性和客户端类型约束。

先用小份合成数据验证时间范围、空集合、字段允许集合、聚合口径与排名，再扩大数据量查看索引和查询计划。MongoDB 是本仓库必学的数据访问分支，深度以能够独立阅读和维护一条查询为门槛，不再扩张成完整 DBA 课程。

**穿插篇目**：05、08～09、29、32、67～68、71、73。

### 4.5 人群导出：从请求到文件，再到签名链接

```text
pre-generate 接口
  → @Async.generateAllZipFilesAsync
  → Redis 锁
  → MySQL count + 分批 SELECT
  → EasyExcel 多文件 → ZIP → S3

export 接口
  → 按组合定位已生成对象
  → CloudFront 签名 / S3 预签名
  → 返回下载 URL
```

本快照一次查一批、按文件行数拆分，提供了资源预算和文件失败窗口的阅读材料。但 `@Async void` 与日志计数不等于持久化任务状态；返回“任务已提交”也不证明进程重启后能够继续。

应掌握：有界执行器、超时和取消、事务与文件边界、锁租约、稳定分页、临时文件回收、签名有效期、导出授权及恢复。教学数据只用合成标识，不使用真实人群和联系方式。

**穿插篇目**：27、31～32、51、54、60、68、70～72、74～76、79、83～85。

### 4.6 运行入口：启动、调度、容器和观测

`IwwServerApplication` 加载业务包；Starter 按注册与条件配置框架对象。Quartz 的 `JobHandlerInvoker` 处理任务调用、日志和有限重试，`IwwAsyncAutoConfiguration` 为 ThreadPoolTaskExecutor 增加 TTL 任务装饰。它并不自动约束所有线程池，也不会装饰默认 common pool。

Server 引入 Actuator 和 Prometheus；仓库有 Dockerfile，但这些文件不能证明已有有效告警、发布回滚和备份恢复。后续必须在独立环境完成观测、故障和恢复实验。

**穿插篇目**：02～03、31～32、36～40、63、65、77～86。

## 5. 从代码直接提炼的反例与验收题

以下是静态阅读发现的设计风险或条件性行为，尚未运行复现。它们进入教学实验，不在本轮修改原仓库。

| 位置与观察 | 具体反例 | 应形成的验收 |
|---|---|---|
| 根 POM 默认跳过测试并带排除规则 | 构建成功但用例未执行 | 在隔离教学副本恢复发现规则，故意错误使构建失败 |
| H2 基类使用 MySQL 模式 | H2 测试通过，但 PostgreSQL SQL／约束行为不同 | 真实 PostgreSQL、MySQL 分别验证实际使用的查询与事务 |
| Token 创建有不同重载，其中实际调用的五参数重载未标同样的事务注解 | 中途失败是否留下部分 Token 数据 | 追踪实际代理入口、事务上下文，再注入中间写入失败；不只按注解外观下结论 |
| 导出分页 SQL 使用 offset／limit，没有 ORDER BY | 数据读取顺序改变或批次更新导致重复／遗漏 | 固定快照与稳定排序，使用行数和校验值核对导出完整性 |
| 分批循环按 count 控制，但未处理空 batch 的推进 | count 后数据减少，查询返回空批，循环无法前进 | 空批退出／错误、截止时间与任务状态都有确定结果 |
| 锁释放使用 GET 比较后 DELETE | 两步之间租约过期，删除后续持有者的锁 | 原子校验释放；长任务还需租约和最终业务约束 |
| 导出对象路径未包含 report_date | 不同数据批次复用相同对象键 | 版本化对象、批次元数据与读取一致性测试 |
| 数据库失败返回空对象／空集合 | 页面把依赖故障显示成真实无数据 | 契约区分无数据、陈旧数据、降级和错误 |
| CompletableFuture.supplyAsync 未指定执行器 | 阻塞数据访问占用公共池，无统一超时预算 | 显式有界执行器、截止时间、上下文隔离与资源回收 |
| ExportableAspect 的写文件调用已注释，部分分支返回 null；不符合 CommonResult 的分支还可能再次 proceed | 没有生成文件，或目标调用次数改变 | 按具体入口验证只调用一次、返回／异常语义和实际输出 |
| UAT 模拟登录、管理端点配置；业务导出未自动继承 SQL 权限 | 登录通过但没有证明对象／数据范围授权 | 两身份、跨范围查询和导出拒绝、模拟登录开关测试 |
| Dockerfile 有两个 ENTRYPOINT，最后一个为 shell 形式，`-D` 位于 `-jar` 之后 | 实际启动命令与预期不同，停止信号未按预期传递 | 核对最终 entrypoint、JVM 参数位置、PID 与优雅停机 |

涉及风险的实验先在合成数据与专用环境中完成。原仓库的 `agents.md`、规范目录和框架层变更限制需要在真正开发该仓库时遵守；当前任务是源码阅读与教学文档修订，不进入原仓库编码流程。

## 6. 必学节点与完成证据

| 节点 | 放置位置 | 本轮阅读对应的学习任务 | 最低完成证据 |
|---|---|---|---|
| I0：仓库定位与基线 | 01～03 | 模块、版本、默认 profile、测试跳过与来源 | 一页架构图、快照记录、隔离环境和测试计划 |
| I1：语言与对象 | 04～10 | 菜单树、VO／DO、泛型、时间和数值 | 自己实现同类小题，正常与反例测试 |
| I2：业务调用链 | 12～22 | 字典 CRUD、MP、多数据源与 H2 边界 | 一条完整链路、真实数据库回归与错误契约 |
| I3：权限与缓存 | 23～28 | Token、身份、数据范围与缓存降级 | 权限矩阵、缓存故障和接口拒绝证据 |
| I4：运行时与异步 | 29～33，并结合 70～72 | Starter、AOP、common pool、异步导出 | 可控故障、显式资源预算和上下文测试 |
| I5：报表与存量维护 | 67～76 | PostgreSQL／Mongo 查询、业务批次、结果契约、导出恢复 | 一条看板查询和一条导出链的独立变更与回归 |
| I6：运行与恢复 | 77～86 | 配置、容器、指标、迁移、备份与事故 | 从独立环境启动、告警、停止和恢复记录 |
| I7：最终考核 | 87～88，归档到 M10 | 优先从 IWW 代表性模块选择递进变更 | 两项变更、至少一项涉及数据／权限／并发或异步，证据闭环 |

这些节点是原篇目内的穿插作业，不是新增八篇文章。路线 B 和 C 都必学 IWW；原四个教学项目与框架拓展定位保留，课程总量仍为 88 篇。

## 7. 核心源码导航

下面链接指向本机原仓库；查看其他快照时需重新核对。

- [根 POM](/Users/00572507/Desktop/java/pom.xml)、[依赖 BOM](/Users/00572507/Desktop/java/iww-dependencies/pom.xml)、[启动模块 POM](/Users/00572507/Desktop/java/iww-server/pom.xml)。
- [字典 Controller](/Users/00572507/Desktop/java/iww-module-system/iww-module-system-biz/src/main/java/com/want/iww/module/system/controller/admin/dict/DictTypeController.java)、[字典 Service](/Users/00572507/Desktop/java/iww-module-system/iww-module-system-biz/src/main/java/com/want/iww/module/system/service/dict/DictTypeServiceImpl.java)、[Mapper](/Users/00572507/Desktop/java/iww-module-system/iww-module-system-biz/src/main/java/com/want/iww/module/system/dal/mysql/dict/DictTypeMapper.java)。
- [字典测试](/Users/00572507/Desktop/java/iww-module-system/iww-module-system-biz/src/test/java/com/want/iww/module/system/service/dict/DictTypeServiceImplTest.java)、[H2 测试基类](/Users/00572507/Desktop/java/iww-framework/iww-spring-boot-starter-test/src/main/java/com/want/iww/framework/test/core/ut/BaseDbUnitTest.java)。
- [登录 Service](/Users/00572507/Desktop/java/iww-module-system/iww-module-system-biz/src/main/java/com/want/iww/module/system/service/auth/AdminAuthServiceImpl.java)、[Token Service](/Users/00572507/Desktop/java/iww-module-system/iww-module-system-biz/src/main/java/com/want/iww/module/system/service/oauth2/OAuth2TokenServiceImpl.java)、[Token Filter](/Users/00572507/Desktop/java/iww-framework/iww-spring-boot-starter-security/src/main/java/com/want/iww/framework/security/core/filter/TokenAuthenticationFilter.java)。
- [菜单树转换](/Users/00572507/Desktop/java/iww-module-system/iww-module-system-biz/src/main/java/com/want/iww/module/system/convert/auth/AuthConvert.java)、[数据权限处理器](/Users/00572507/Desktop/java/iww-framework/iww-spring-boot-starter-biz-data-permission/src/main/java/com/want/iww/framework/datapermission/core/db/DataPermissionRuleHandler.java)。
- [CDP Controller](/Users/00572507/Desktop/java/iww-module-cdp/iww-module-cdp-biz/src/main/java/com/want/iww/module/cdp/controller/admin/wtx/WtxConsumerAssetSummaryController.java)、[CDP 查询／缓存](/Users/00572507/Desktop/java/iww-module-cdp/iww-module-cdp-biz/src/main/java/com/want/iww/module/cdp/service/wtx/WtxCdpServiceImpl.java)。
- [通用 Mongo 查询](/Users/00572507/Desktop/java/iww-module-report/iww-module-report-biz/src/main/java/com/want/iww/module/report/service/sharequery/ShareQueryService.java)、[集团业绩查询](/Users/00572507/Desktop/java/iww-module-report/iww-module-report-biz/src/main/java/com/want/iww/module/report/service/entiregroup/performance/GroupPerformanceServiceImpl.java)。
- [人群导出 Service](/Users/00572507/Desktop/java/iww-module-cdp/iww-module-cdp-biz/src/main/java/com/want/iww/module/cdp/service/wtx/WtxGrowthOpportunityExportService.java)、[导出 Mapper](/Users/00572507/Desktop/java/iww-module-cdp/iww-module-cdp-biz/src/main/java/com/want/iww/module/cdp/dal/mysql/wtx/WtxGrowthOpportunityAudienceExportMapper.java)、[导出 SQL](/Users/00572507/Desktop/java/iww-module-cdp/iww-module-cdp-biz/src/main/resources/mapper/wtx/WtxGrowthOpportunityAudienceExportMapper.xml)。
- [异步配置](/Users/00572507/Desktop/java/iww-framework/iww-spring-boot-starter-job/src/main/java/com/want/iww/framework/quartz/config/IwwAsyncAutoConfiguration.java)、[导出切面](/Users/00572507/Desktop/java/iww-framework/iww-spring-boot-starter-web/src/main/java/com/want/iww/framework/desensitize/core/slider/handler/ExportableAspect.java)、[Dockerfile](/Users/00572507/Desktop/java/iww-server/Dockerfile)。

下一步以修订后的 [Java 教学博客大纲](./Java-教学博客大纲.md) 为实际学习安排；本记录用于追溯穿插知识点为何来自这些代码。
