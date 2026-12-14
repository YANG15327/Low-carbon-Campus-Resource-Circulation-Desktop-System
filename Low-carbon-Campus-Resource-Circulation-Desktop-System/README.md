# 低碳校园资源循环流转桌面系统

高校校园闲置物品（教材、数码配件、文体用品、生活物资）二手流转的本地桌面管理系统。
Java 17 + HTML/CSS/ES Modules + 内置本地 HTTP 服务 + SQLite（JDBC），Maven 构建，
最终交付为可 `java -jar` 直接运行的单文件 Fat Jar。

## 功能概览

- **账号**：注册 / 登录 / 退出，SHA-256 + 随机盐密码存储，HttpOnly 会话 Cookie。
- **物品**：发布、编辑、下架、分类 / 关键词 / 状态 / 价格区间检索、图片上传。
- **交易**：预订、购买、取消预订，物品状态与流转记录联动。
- **售后**：购买完成 7 天内无理由退货退款，退货后物品重新上架且不可再评价。
- **信用**：完成交易与好评加分，差评 / 爽约 / 违规扣分；低于 80 分仅限制预订与购买。
- **评价**：交易双方互评（1–5 星 + 评语），同一交易每人一次。
- **个人中心**：信用分等级、个人成交 / 收藏 / 评价数据、资料与密码修改。
- **统计**：学生看个人数据，管理员看全平台数据；柱状图 + CSV 导出。
- **后台**：用户列表、违规物品下架、分类维护。
- **演示数据**：20 件带真实照片的物品、7 个学生账号、收藏 / 流转 / 评价记录。

## 技术栈与架构

```text
浏览器（HTML / CSS / ES Modules）
        │ HTTP + Cookie 会话
        ▼
HtmlAppServer（生命周期 / 异常边界 / 单线程执行）
  ├── StaticFiles      静态资源
  ├── ApiRouter        方法 + 路径模板 → 控制器
  ├── SessionStore     Cookie 会话
  └── controllers/     Auth / Item / Category / Favorite /
                       Flow / Profile / Statistics / Admin
        │
        ▼
ApiContext（查询串 / 表单 / 路径参数 / 登录校验 / 响应）
        │
JsonViews（模型 → JSON，批量装配 + 昵称缓存）
        │
Service（业务规则、权限、事务）→ DAO（JDBC）→ SQLite
```

已落地设计模式：**单例（DBManager）**、**DAO 模式**、**建造者（ItemSearchCriteria / Json）**、
**外观（AppServices）**、**模板方法（TransactionTemplate）**、**命令 + 前端控制器（ApiRouter）**。
详见 [docs/07-重构报告.md](docs/07-重构报告.md)。

## 项目结构

```text
├── pom.xml                        # Maven：编译、测试、JaCoCo、Shade Fat Jar
├── sql/schema.sql                 # SQLite 数据库初始化脚本
├── docs/                          # 需求 / 设计 / 数据库 / 分工 / 演示数据 / 部署 / 重构 / 测试
├── reports/                       # 课程设计报告、实验报告、测试报告、PPT、演示视频
├── release/                       # 交付目录：Fat Jar + 启动脚本 + 快速说明
└── src/
    ├── main/java/com/campus/recycle/
    │   ├── model/                 # 不可变实体、枚举、检索条件
    │   ├── dao/                   # DaoSupport + 10 个 DAO（含批量查询）
    │   ├── service/               # 业务规则、权限、事务边界
    │   ├── util/                  # DBManager / PasswordUtil / Validator / TransactionTemplate
    │   ├── exception/             # 统一业务异常体系
    │   ├── db/                    # DatabaseInitializer + DemoDataSeeder
    │   └── ui/                    # 入口、HTTP 服务器、web 层与控制器
    ├── main/resources/
    │   ├── ui/                    # index.html、styles.css、js/（11 个 ES Module）
    │   └── demo/                  # 20 张演示物品真实照片
    └── test/java/com/campus/recycle/   # 128 个 JUnit 5 用例
```

## 构建与测试

环境：JDK 17+、Maven 3.8+。

```bash
# 编译 + 128 个测试 + JaCoCo 覆盖率 + Fat Jar
mvn clean verify

# 只跑测试
mvn test

# 输出
target/campus-recycle-1.0.0.jar     # Fat Jar，约 15 MB
target/site/jacoco/index.html       # 覆盖率报告（行 87.5% / 分支 67.2%）
target/surefire-reports/            # 测试明细
```

## 运行

```bash
# 开发期直接运行
mvn exec:java

# 运行打包后的 Fat Jar
java -jar target/campus-recycle-1.0.0.jar

# 指定端口 / 数据库 / 不打开浏览器
java -jar campus-recycle.jar --port 18080 --db data/recycle.db --no-browser
```

启动后浏览器自动打开 `http://127.0.0.1:<端口>/`，控制台同时输出访问地址。
服务只监听 `127.0.0.1`，不需要联网。首次启动会自动建表并写入默认分类、管理员与演示数据。

更完整的部署、备份、排障说明见 [docs/06-部署说明.md](docs/06-部署说明.md)；
交付目录见 [release/](release/)。

## 演示数据

| 数据 | 数量 | 说明 |
| --- | --- | --- |
| 学生账号 | 7 | 密码均为 `campus2026`；`wanghaoran` 信用 78，用于演示受限交易 |
| 闲置物品 | 20 | 覆盖 5 个分类，含在售 / 已预订 / 已售出 / 已下架 |
| 物品照片 | 20 | 真实商品实拍图，JPEG，随程序打包在 `src/main/resources/demo/` |
| 收藏 / 流转 / 评价 | 15 / 6 / 6 | 可直接在界面中操作 |

管理员账号：`admin / admin123`。演示照片来自公开网络商品实拍图，仅用于课程演示，
公开发布前请替换为自有拍摄或授权素材；来源与处理方式见
[docs/05-演示数据说明.md](docs/05-演示数据说明.md)。

## 迭代进度

- [x] 迭代 1：需求规格、系统设计（UML）、数据库设计、小组分工
- [x] 迭代 2：核心业务模块、JDBC 数据访问层、JUnit 测试
- [x] 迭代 3：完整业务闭环（收藏 / 流转 / 退货 / 评价 / 信用 / 统计 / 后台）+ HTML 工作台
- [x] 迭代 4：重构（路由 / JSON / 会话 / 事务 / 批量查询 / 前端模块化）、128 个测试与覆盖率、
  Fat Jar 打包、部署说明、课程设计报告与实验报告、演示 PPT 与视频

## 文档与交付物

| 文档 | 内容 |
| --- | --- |
| [01-需求规格说明书.md](docs/01-需求规格说明书.md) | 角色、功能与非功能需求 |
| [02-系统设计说明书.md](docs/02-系统设计说明书.md) | 分层架构、UML 类图与时序图 |
| [03-数据库设计.md](docs/03-数据库设计.md) | E-R、8 张表、索引与设计说明 |
| [04-小组分工.md](docs/04-小组分工.md) | 成员职责与各迭代分工 |
| [05-演示数据说明.md](docs/05-演示数据说明.md) | 演示账号、物品清单、照片来源 |
| [06-部署说明.md](docs/06-部署说明.md) | 环境、启动、备份、排障 |
| [07-重构报告.md](docs/07-重构报告.md) | 坏味道、设计模式、重构前后指标 |
| [08-测试报告.md](docs/08-测试报告.md) | 测试策略、128 个用例、覆盖率、缺陷、性能 |
| [课程设计报告.docx](reports/课程设计报告.docx) | 完整课程设计报告（含截图与图表） |
| [实验报告一](reports/实验报告一-需求分析与系统设计.docx) / [二](reports/实验报告二-数据层与核心业务.docx) / [三](reports/实验报告三-完整业务闭环与工作台.docx) / [四](reports/实验报告四-重构测试与交付.docx) | 四次迭代的实验报告 |
| [测试报告.docx](reports/测试报告.docx) / [部署说明.docx](reports/部署说明.docx) | 系统测试报告与部署说明 |
| [小组演示.pptx](reports/小组演示.pptx) / [软件运行演示.mp4](reports/软件运行演示.mp4) | 答辩 PPT 与软件运行视频 |
