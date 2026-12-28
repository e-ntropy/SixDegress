# Six Degrees 数据库 ER 图

本文档描述用户、文件、交易、评论、标签五个模块的实体关系。

- 初始化 SQL：[database-init.sql](database-init.sql)
- 数据库：MySQL 8.x
- 数据库名：`six_degress`
- 图示范围：初始化 SQL 中的 11 张表
- 所有表均包含 `create_time`、`update_time` 时间字段

以下 Mermaid 图与文件一期表结构同步。原 [PNG](er-diagram.png) 和 SVG 为早期版本。

> 图中 `tb_file_delete` 是文件删除快照表，不对 `tb_file_basic` 建外键，因此没有关系连线；说明见下文“无外键的文件删除快照表”。

## 实体关系图（Mermaid 源）

```mermaid
erDiagram
    direction LR

    tb_user_login {
        BIGINT id PK "主键"
        VARCHAR user_id UK "用户ID"
        VARCHAR password "加密密码"
        TINYINT deleted "0删除 1未删除"
        DATETIME create_time "创建时间"
        DATETIME update_time "更新时间"
    }

    tb_user_info {
        BIGINT id PK "主键"
        BIGINT user_id UK "登录表ID"
        VARCHAR user_name "用户名"
        TINYINT user_gender "0男 1女"
        VARCHAR user_signature "个性签名"
        VARCHAR user_profile "头像链接"
        DECIMAL money "用户资产"
        DATETIME create_time "创建时间"
        DATETIME update_time "更新时间"
    }

    tb_user_friend {
        BIGINT id PK "主键"
        BIGINT user_id "用户ID"
        BIGINT friend_id "好友ID"
        INT friend_closeness "亲密度"
        DATETIME create_time "创建时间"
        DATETIME update_time "更新时间"
    }

    tb_file_basic {
        BIGINT file_id PK "主键"
        VARCHAR file_url "文件地址"
        TINYINT file_status "0上传中 1完成 2失败"
        BIGINT file_size "文件大小"
        VARCHAR file_hash UK "文件哈希"
        DATETIME create_time "创建时间"
        DATETIME update_time "更新时间"
    }

    tb_file_info {
        BIGINT info_id PK "主键"
        BIGINT file_id UK "文件ID"
        VARCHAR file_name "文件名"
        VARCHAR description "文件描述"
        BIGINT file_view "浏览量"
        BIGINT file_download "下载量"
        BIGINT owner_id "所有者ID"
        TINYINT permission "0公开 1好友 2自己"
        DECIMAL file_price "文件价格"
        DATETIME create_time "创建时间"
        DATETIME update_time "更新时间"
    }

    tb_file_delete {
        BIGINT id PK "删除记录ID"
        BIGINT file_id UK "被删除文件ID（快照，无外键）"
        VARCHAR file_url "删除时的物理存储引用快照"
        DATETIME create_time "创建时间"
        DATETIME update_time "更新时间"
    }

    tb_transaction_info {
        BIGINT id PK "主键"
        BIGINT transaction_id UK "流水单号"
        BIGINT file_id "文件ID"
        DECIMAL file_price "交易价格"
        DECIMAL user_profit "用户收益"
        DECIMAL profit_percent "收益比例"
        DATETIME create_time "创建时间"
        DATETIME update_time "更新时间"
    }

    tb_comment_info {
        BIGINT id PK "主键"
        BIGINT file_id "文件ID"
        BIGINT commenter_user_id "评论人ID"
        TEXT comment "评论内容"
        TINYINT deleted "0删除 1未删除"
        DATETIME create_time "创建时间"
        DATETIME update_time "更新时间"
    }

    tb_reply_info {
        BIGINT reply_id PK "主键"
        BIGINT comment_id "评论ID"
        BIGINT reply_user_id "回帖用户ID"
        BIGINT replied_id "被回复的回复ID"
        TEXT reply_comment "回复内容"
        TINYINT deleted "0删除 1未删除"
        DATETIME create_time "创建时间"
        DATETIME update_time "更新时间"
    }

    tb_tag_info {
        VARCHAR tag_id PK "标签ID"
        VARCHAR tag_name UK "标签名"
        BIGINT tag_view "浏览量"
        TINYINT deleted "0删除 1未删除"
        DATETIME create_time "创建时间"
        DATETIME update_time "更新时间"
    }

    tb_file_tag {
        BIGINT id PK "主键"
        BIGINT file_id "文件ID"
        VARCHAR tag_id "标签ID"
        DATETIME create_time "创建时间"
        DATETIME update_time "更新时间"
    }

    tb_user_login ||--o| tb_user_info : "user_id"
    tb_user_login ||--o{ tb_user_friend : "user_id"
    tb_user_login ||--o{ tb_user_friend : "friend_id"
    tb_user_login ||--o{ tb_file_info : "owner_id"
    tb_user_login ||--o{ tb_comment_info : "commenter_user_id"
    tb_user_login ||--o{ tb_reply_info : "reply_user_id"

    tb_file_basic ||--o| tb_file_info : "file_id"
    tb_file_basic ||--o{ tb_transaction_info : "file_id"
    tb_file_basic ||--o{ tb_comment_info : "file_id"
    tb_file_basic ||--o{ tb_file_tag : "file_id"

    tb_tag_info ||--o{ tb_file_tag : "tag_id"
    tb_comment_info ||--o{ tb_reply_info : "comment_id"
    tb_reply_info |o--o{ tb_reply_info : "replied_id"
```

## 关系说明

| 主表 | 从表 | 关联字段 | 基数 | 说明 |
| --- | --- | --- | --- | --- |
| `tb_user_login` | `tb_user_info` | `id` → `user_id` | 1 : 0..1 | 登录账号与用户信息一对一，`user_id` 唯一 |
| `tb_user_login` | `tb_user_friend` | `id` → `user_id` | 1 : 0..* | 用户发起的好友关系 |
| `tb_user_login` | `tb_user_friend` | `id` → `friend_id` | 1 : 0..* | 被添加为好友的用户 |
| `tb_user_login` | `tb_file_info` | `id` → `owner_id` | 1 : 0..* | 文件所有者 |
| `tb_user_login` | `tb_comment_info` | `id` → `commenter_user_id` | 1 : 0..* | 评论人 |
| `tb_user_login` | `tb_reply_info` | `id` → `reply_user_id` | 1 : 0..* | 回复人 |
| `tb_file_basic` | `tb_file_info` | `file_id` → `file_id` | 1 : 0..1 | 文件基础信息与文件详细信息一对一 |
| `tb_file_basic` | `tb_transaction_info` | `file_id` → `file_id` | 1 : 0..* | 文件产生的交易账单 |
| `tb_file_basic` | `tb_comment_info` | `file_id` → `file_id` | 1 : 0..* | 文件的评论 |
| `tb_file_basic` | `tb_file_tag` | `file_id` → `file_id` | 1 : 0..* | 文件标签关联 |
| `tb_tag_info` | `tb_file_tag` | `tag_id` → `tag_id` | 1 : 0..* | 标签被文件引用 |
| `tb_comment_info` | `tb_reply_info` | `id` → `comment_id` | 1 : 0..* | 评论下的回复 |
| `tb_reply_info` | `tb_reply_info` | `reply_id` → `replied_id` | 0..1 : 0..* | 回复可以引用另一条回复，形成回复树 |

### 无外键的文件删除快照表

`tb_file_delete` 是文件删除前写入的快照表，不与 `tb_file_basic` 建立外键，也不在上面的关系图中连线：

- 文件删除流程会先把 `file_id` 与 `file_url` 写入 `tb_file_delete`，随后物理删除 `tb_file_info`、`tb_file_basic` 中的对应记录；
- 因为原文件记录随后不存在，`tb_file_delete.file_id` 不设置指向 `tb_file_basic` 的外键；
- `file_id` 上的唯一索引 `uk_tb_file_delete_file_id` 用于防止同一文件重复写入删除快照；
- 删除快照保存的是删除瞬间的数据，不是数据库外键关系；文件记录被删除后，`tb_file_delete` 记录仍然保留。

## 建表时的类型和处理说明

为使 SQL 能在 MySQL 8 直接执行，并结合项目已有 MyBatis-Plus 实体风格，对原始设计做了以下规范化处理。

| 项目 | 原设计 | 本方案 | 原因 |
| --- | --- | --- | --- |
| 主键、外键 | `INTEGER8` / `INTEGER11` | `BIGINT` | 统一为 8 字节整数，并能被 MyBatis-Plus / Java `Long` 映射 |
| `tb_user_login.user_id` | `VARCHAR(32)` | 保留 `VARCHAR(32)` | 这是用户业务标识，不是登录表数值主键；其余外键按原备注关联 `tb_user_login.id` |
| 时间字段 | 原始设计未提供 | 所有表增加 `create_time`、`update_time` | 统一记录创建时间和最后更新时间，使用 `DATETIME(6)` |
| 状态字段 | `INTEGER1` | `TINYINT` | 状态、性别、权限、删除标记的取值范围很小 |
| 数量字段 | `INTEGER8` / `INTEGER11` | `BIGINT UNSIGNED` | 浏览、下载、文件大小等计数可能超过 32 位 |
| 金额字段 | `BIGDECIMAL` | `DECIMAL(18, 2)` | `BIGDECIMAL` 不是合法的 MySQL 类型；金额需要精确小数 |
| 收益比例 | `BIGDECIMAL` | `DECIMAL(5, 2)` | 支持 `0.00` 到 `100.00` 的比例值 |
| 文件哈希 | `INTEGER8` | `VARCHAR(64)` | 文件哈希通常是 MD5（32 位）或 SHA-256（64 位）十六进制串，不能存为整数 |
| 文件地址 | `VARCHAR(32)` | `VARCHAR(512)` | URL 通常远长于 32 个字符 |
| 头像地址 | `VARCHAR(32)` | `VARCHAR(512)` | 头像 URL 可能较长 |
| 文件名 | `VARCHAR(16)` | `VARCHAR(255)` | 避免正常文件名被截断 |
| 文件描述 | `VARCHAR(64)` | `VARCHAR(512)` | 为描述内容留出足够空间 |
| 标签名 | `VARCHAR(11)` | `VARCHAR(32)` | 中文标签名和更长的标签名需要更多空间 |
| 用户签名字段 | `user_signatuere` | `user_signature` | 修正拼写 |
| 文件标签的 `tag_id` | `INTEGER11` | `VARCHAR(8)` | 与 `tb_tag_info.tag_id` 的类型保持一致 |
| 流水单号 | `INTEGER11` | `BIGINT UNSIGNED` | 保证唯一且可存放更长的数字流水号 |
| 好友关系的联合索引 | 普通联合索引 | `UNIQUE (user_id, friend_id)` | 防止同一对好友被重复写入 |
| 文件标签的联合索引 | 两个普通索引 | `UNIQUE (file_id, tag_id)` + 单独 `tag_id` 索引 | 防止同一文件重复绑定同一标签，并保证外键查询性能 |
| 用户信息、文件信息的关联字段 | 外键 | 外键 + 唯一索引 | 明确为 1 : 0..1 关系，防止一个登录账号对应多条用户信息 |
| 文件删除快照表 | 后续新增 | 独立表 `tb_file_delete`，`file_id` 唯一，不建指向 `tb_file_basic` 的外键 | 保存被删除文件的 `file_id`、`file_url` 快照；原文件记录随后被物理删除，不能再用外键引用 |

## 时间字段约定

所有 11 张表均包含以下时间字段：

```sql
create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
    ON UPDATE CURRENT_TIMESTAMP(6)
```

说明：

- `create_time`：记录创建时间，插入时由 MySQL 自动填充
- `update_time`：记录最后更新时间，第一次插入时自动填充；其他字段发生更新时由 MySQL 自动更新
- 如果只希望业务操作修改 `update_time`，也可以在应用中显式赋值并关闭该列的自动更新属性
- 时间字段不参与业务唯一索引；当前所有表都已加入这两个字段

## 删除标记说明

原始设计标注：

```text
0-删除
1-未删除
```

本方案保留原始语义，SQL 中 `deleted` 默认值为 `1`（未删除），但该约定与常见项目通常使用的“0-未删除、1-删除”相反。如果实际业务期望相反，需要同时修改：

- 初始化 SQL 中的字段注释和默认值
- MyBatis-Plus 查询条件
- 所有软删除更新语句
- 前端对删除状态的解释

## 需要确认的设计问题

1. **交易账单缺少用户维度**
   - 目前 SQL 中的 `tb_transaction_info` 只有 `file_id`、价格和收益字段，以及 `create_time`/`update_time`；没有买家 ID、卖家 ID（交易时间可由 `create_time` 表示）。
   - `user_profit` 的归属对象不明确，无法仅凭当前字段判断收益应归属于文件所有者还是其他用户。
   - 当前 SQL 未擅自增加字段；交易相关设计文档已提出新增买家、卖家等字段，但尚未同步到 `database-init.sql`，本 ER 图以当前 SQL 为准。

2. **`tb_reply_info.replied_id` 的语义**
   - 当前按自引用处理：`replied_id` 指向 `tb_reply_info.reply_id`，表示回复某条已有回复。
   - 回复顶层评论时，该字段可为 `NULL`；如果业务要求必填，或者需要表示“被回复的评论 ID”，则需要调整外键目标和非空约束。

3. **好友关系的方向**
   - 当前好友表按“用户 → 好友”的方向保存一条关系，未强制双向同时存在。
   - 如果好友关系应当是双向的，需要在业务层同时维护两个方向，或调整为单独的好友关系模型。

## 当前项目中的使用位置

- 本 SQL 文件：[docs/database-init.sql](database-init.sql)
- [运行脚本](../starter/src/main/resources/db/migration/V1__initial_schema.sql) 初始化用户登录、资料、好友关系和三张文件表。好友关系用于只读可见性判断。文件记录物理删除，删除快照单独保留。
