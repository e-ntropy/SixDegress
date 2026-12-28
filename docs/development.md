# 团队开发指南

两个仓库都使用 `dev/entropy`。第一次克隆按[首页快速开始](../README.md#协作开发快速开始)操作。每个人使用独立数据库、文件目录和凭据。仓库只共享源码、依赖版本、结构迁移和配置模板。

## 选择运行方式

| 本机已有工具 | 运行方式 | 数据位置 |
| --- | --- | --- |
| Docker Compose v2+、Node.js 24 | 在后端运行 `node scripts/init-dev.mjs` 和 `docker compose up -d --build` | Compose 命名卷 |
| Docker、JDK 17、Node.js 24 | 运行初始化脚本后用 `docker compose up -d --wait db`，再在本机运行 Java | 数据库在卷中，文件在后端工作目录 |
| MySQL 8、JDK 17、Node.js 24 | 按下方原生 MySQL 步骤建库，再运行 Java | 本机 MySQL 及后端工作目录 |

所有命令都在对应仓库根目录执行。容器模式无需本机安装 JDK、Maven 或 MySQL。第一次构建需下载镜像和 Java 依赖。前端使用 `npm ci` 和 `npm run dev`，可在后端更新期间保持独立运行。

### Compose 日常使用

```sh
docker compose config --quiet
docker compose up -d --build
docker compose ps
docker compose logs --tail 80 api
docker compose exec db mysql -u sixdegrees_dev -p six_degress
```

在 MySQL 密码提示处输入个人 `.env` 中的 MYSQL_PASSWORD。在客户端执行 `SHOW TABLES;` 和 `SELECT version, script, success FROM flyway_schema_history;`。首次启动会看到六张业务表和一张版本表。没有预置登录账号。

- MySQL 健康检查会实际使用应用账号连接数据库。API 等数据库就绪后才启动，看到 `Started SixDegreesApplication` 后再执行联调。
- 停止用 `docker compose stop`，原样恢复用 `docker compose start`。更新代码后用 `docker compose up -d --build`。普通 `docker compose down` 保留卷。**不要加 `-v`**，它会删除数据库、头像和私有文件。
- 卷 `mysql-data`、`avatars`、`private-files` 按 Compose 项目名隔离。如果电脑上有多份克隆，首次运行前给每份 `.env` 设置不同的 `COMPOSE_PROJECT_NAME` 和端口。改项目名会选中另一组卷。
- 切换容器与原生 Java 时应同时考虑文件目录。相同数据库指向不同文件目录会导致有记录但无法下载。备份和恢复时把三者放在同一时间点。

## 原生 MySQL

仅适用于本机空库，在后端根目录执行以下命令。

```sh
node scripts/init-dev.mjs --native
mysql -u root -p
```

进入 MySQL 客户端执行以下命令。仅首次建库需要本机管理员权限，遇到错误先停止并核对，勿对已有库重复执行。

```sql
SOURCE .local/bootstrap.sql
EXIT
```

脚本会生成随机开发账号密码，创建 `six_degress` 和仅允许本机连接的应用账号 `sixdegrees_dev`，权限限定在该库。使用已有用户时不执行建库 SQL，直接修改本地配置。生成的 `.local/bootstrap.sql` 含个人凭据，已被 Git 和容器构建排除。

### 在本机运行 Java

Windows PowerShell 使用以下命令。

```powershell
.\mvnw.cmd clean package
java -jar starter/target/six-degrees-starter-0.0.1-SNAPSHOT.jar
```

macOS 或 Linux 使用 `sh mvnw clean package`，后续 Java 命令相同。IDE 启动类为 `com.sixdegrees.SixDegreesApplication`，工作目录设为后端仓库根目录，使 Spring 能读取 `.env`。原生 Java 默认把头像和私有文件分别存放在 `uploads/` 与 `file-data/`。请保持两者隔离。单独执行 `sh mvnw test` 或 `.\mvnw.cmd test` 使用 H2，不需要配置 MySQL。

## 本地配置

`node scripts/init-dev.mjs` 只在没有 `.env` 时生成配置，重复运行保留原值。使用简单的 `KEY=value`，系统环境变量优先。模板见 [.env.example](../.env.example)。不要提交真实凭据，也不要转发包含密码的完整 Compose 配置。

| 变量 | 作用 |
| --- | --- |
| MYSQL_PORT | Compose 默认暴露在 127.0.0.1 的 3307 端口，原生初始化默认 3306。容器间始终连接 db 的 3306 端口 |
| MYSQL_USERNAME、MYSQL_PASSWORD | 个人开发库账号与密码。官方 MySQL 镜像仅在空卷首次启动时用这些值建账号 |
| MYSQL_ROOT_PASSWORD | 只传给 MySQL 容器，不传给 API |
| MYSQL_URL | 原生 Java 可覆盖完整 JDBC URL。默认库名为 `six_degress`，连接会话使用 UTC |
| SERVER_PORT | 后端对宿主机提供的端口，默认 8080 |
| APP_JWT_SECRET、APP_FILE_ACCESS_TICKET_SECRET | 两个独立的随机密钥。修改后要重新登录或重新申请临时链接 |
| APP_FILE_ACCESS_TICKET_TTL | 播放与下载票据的有效期，默认 30m |
| APP_UPLOAD_DIR、APP_FILE_STORAGE_DIR | 原生 Java 的头像和私有文件目录。容器分别挂载到 /data/uploads 和 /data/private |

示例：后端 `.env` 设置 `SERVER_PORT=18080` 时，在前端仓库新建 `.env.local`，写入以下两行并重启 Vite。

```dotenv
DEV_PROXY_TARGET=http://127.0.0.1:18080
DEV_PORT=15173
```

前端保留 `VITE_API_BASE_URL=/api`。只在本地运行这些开发配置，跨主机部署需要独立的数据库 TLS、访问控制和密钥设置。

## 已有库

**已有数据不要直接重建或导入设计稿。** 先备份数据库、头像和私有文件。启动前确定目标库名、端口与磁盘路径。Flyway 默认拒绝给有业务表且没有迁移历史的库自动打基线。

1. 先用数据库副本验证，核对六张表的列、索引、外键和状态含义是否与 [V1](../starter/src/main/resources/db/migration/V1__initial_schema.sql) 一致。如果是原 main 的双表库，按下方专门步骤操作。其他不匹配的库先核对差异，不能直接标记成 V1。
2. 仅当原库已完整符合 V1 且无历史表时，首次以原生 Java 启动，在上述 JAR 命令末尾追加 `--spring.flyway.baseline-on-migrate=true --spring.flyway.baseline-version=1`。这一步会写入版本记录并跳过 V1。确认迁移成功后，后续使用普通启动命令。
3. 已有 Flyway 历史表时直接按正常方式启动。迁移报错先确认是否连接了正确的库，切勿手工删除历史记录或修改校验和。

### 从原 main 双表库升级

适用于仅含 `tb_user_login`、`tb_user_info` 且两表与 V1 定义一致、没有迁移历史的库。在完成备份并核对结构后，对副本执行一次以下命令。请先停掉使用同一库的其他后端实例，并确认本机 `.env` 指向该副本。

```sh
java -jar starter/target/six-degrees-starter-0.0.1-SNAPSHOT.jar --spring.flyway.baseline-on-migrate=true --spring.flyway.baseline-version=0
```

基线版本必须是 **0**，这样 Flyway 会执行 V1，通过 `CREATE TABLE IF NOT EXISTS` 保留两张原表并新增好友和文件四张表。核对原有账号、资料、六张业务表和版本历史后，后续正常启动。不要把自动基线配置写入共用配置文件。

Spring Boot 2.7.18 管理的 Flyway 8.5.13 在 MySQL 8.4 上会发出版本兼容提醒。已在 MySQL 8.4.13 上验证空库迁移、再次启动的版本校验和应用读写。后续迁移仍需用真实 MySQL 验证，H2 只覆盖业务测试。

### 后续协作

将结构变更作为新文件提交到 `starter/src/main/resources/db/migration/`，例如 `V2__add_file_index.sql`。合并前先拉取开发分支，检查版本号唯一。已经在团队环境应用的脚本保持原样。变更同时更新 `starter/src/test/resources/schema-test.sql`，并在空库、上一版数据库副本和 H2 测试中验证。MySQL DDL 可能部分生效，升级前应备份。完整设计稿 `docs/database-init.sql` 仅供参考。

## 验收和排错

前端启动后，另开终端进入前端目录运行 `npm run smoke`。该命令通过 Vite 代理创建一个本地随机账号，验证登录、个人资料、私有文件上传、搜索、分段下载和删除。会保留测试账号、资料及一条删除快照，仅对自己的开发库运行。

| 现象 | 检查方法 |
| --- | --- |
| 端口占用 | 修改后端 MYSQL_PORT 或 SERVER_PORT，前端按需改 DEV_PROXY_TARGET 或 DEV_PORT，重启对应服务 |
| 数据库拒绝登录 | 已有卷不会随 .env 改密。恢复与该卷匹配的个人配置，或由管理员同步更改数据库账号 |
| 代理连接失败 | 查看 `docker compose ps` 和 API 日志，核对后端端口，代理地址末尾不加 /api |
| 登录后立即返回 401 | 切换环境或更换 JWT 密钥后重新登录 |
| 配置解析失败 | 确认从仓库根目录启动，个人 .env 项目齐全。旧版配置请对照模板补充 |
