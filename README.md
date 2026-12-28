# Six Degrees

基于 **Java 8 + Spring Boot 2.7.18** 的多模块项目，依赖方向为：

```text
starter ──▶ web ──▶ service ──▶ repository ──▶ mapper ──▶ entity
               │          │
               └──────────┴──▶ sdk
```

当前实现账号认证、个人资料和[文件管理一期](docs/file-mvp.md)。

- `entity` 包含用户实体及文件数据模型
- `mapper` 通过 MyBatis-Plus `BaseMapper` 访问 `tb_user_login`
- `repository` 封装对 Mapper 的操作，提供 Repository 接口和实现类
- `sdk` 提供 DTO、请求/响应模型、服务接口、统一响应 `Result<T>` 和异常
- `service` 实现用户注册、用户查询和 Spring Security `UserDetailsService`
- `web` 通过 `AuthController`、`UserInfoController`、`FileController`、`FilePlaybackController`、`FileDownloadController` 对外提供 REST 接口
- `starter` 负责启动、MySQL、Spring Security、JWT 和全局异常处理
- 所有登录用户权限相同，不区分管理员和普通用户
- 已引入 Lombok 简化实体、DTO、请求对象和构造器注入代码

## 模块职责（以账号模块为例）

| 模块 | 职责 | 主要依赖 |
| --- | --- | --- |
| `starter` | 启动类、`application.yml`、`schema.sql`、Spring Security、JWT、全局异常处理、启动地址打印 | `web`、`sdk`、MySQL 驱动（测试使用 H2） |
| `web` | REST Controller：`AuthController` | `service`、`sdk`、Spring Web/Validation |
| `service` | `UserLoginServiceImpl`、`UserLoginDetailsService` | `repository`、`entity`、`sdk`、Spring Security Core/Crypto |
| `repository` | Repository 接口与实现类：`UserLoginRepository`、`UserLoginRepositoryImpl` | `mapper`、`entity`、Spring Context |
| `mapper` | `UserLoginMapper`，继承 MyBatis-Plus `BaseMapper<UserLogin>` | `entity`、MyBatis-Plus Boot Starter |
| `entity` | 数据库实体 `UserLogin`，映射表 `tb_user_login` | `mybatis-plus-annotation` |
| `sdk` | 服务接口、DTO、请求/响应模型、异常、`Result<T>`、`ResultCode` | 无内部模块依赖 |

> `BaseMapper` 与 `LambdaQueryWrapper` 属于 **MyBatis-Plus**，不是原生 MyBatis 自带能力。本项目通过 `mybatis-plus-boot-starter` 3.5.7 使用这些能力。

## 数据访问

- 表：`tb_user_login`
- 实体：`com.sixdegrees.entity.UserLogin`
- Mapper：`com.sixdegrees.mapper.UserLoginMapper`
- Repository：`com.sixdegrees.repository.UserLoginRepository`，实现类为 `com.sixdegrees.repository.impl.UserLoginRepositoryImpl`
- 主键：`id`，`BIGINT AUTO_INCREMENT`
- 业务用户标识：`user_id`，`VARCHAR(32)`，唯一索引
- 密码：`password`，保存 BCrypt 加密后的值，不保存明文
- 删除标记：`deleted`，`0-删除`、`1-未删除`
- 时间字段：`create_time`、`update_time`
- `create_time` / `update_time` 在 MySQL 中由 `CURRENT_TIMESTAMP(6)` 维护
- `UserLoginRepositoryImpl` 使用 `Wrappers.lambdaQuery()` 按 `user_id` 和 `deleted` 构造查询条件
- 启动类上的 `@MapperScan("com.sixdegrees.mapper")` 负责扫描 Mapper 接口

`starter/src/main/resources/schema.sql` 会在应用启动时初始化 `tb_user_login` 表：

```sql
CREATE TABLE IF NOT EXISTS tb_user_login (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id VARCHAR(32) NOT NULL,
    password VARCHAR(64) NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 1,
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_tb_user_login_user_id (user_id),
    KEY idx_tb_user_login_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
```

运行时初始化登录、资料、好友关系、文件基础信息、文件详情和删除快照六张表。完整设计共 11 张表，见 [SQL](docs/database-init.sql) 与 [ER 图](docs/er-diagram.md)。

## 认证设计

### 认证流程

1. 调用 `POST /api/auth/register` 注册，提交 `userId` 和 `password`
2. 密码经 `BCryptPasswordEncoder` 加密后写入 `tb_user_login.password`
3. 调用 `POST /api/auth/login` 提交 `userId` 和 `password`
4. `DaoAuthenticationProvider` 通过 `UserLoginDetailsService` 校验账号和 BCrypt 密码
5. 校验成功后签发 HS256 JWT，默认有效期 2 小时，JWT 的 `sub` 为 `userId`
6. 客户端在后续请求中携带 `Authorization: Bearer <token>`
7. 受保护接口通过 OAuth2 Resource Server 校验 JWT 签名、签发方和过期时间

JWT 是无状态的，服务端不保存 Session，也不使用 Cookie。安全配置关闭了 CSRF、HTTP Basic、表单登录和默认 Logout。

### 权限规则

- 所有登录用户权限相同，没有 `ADMIN` / `USER` 角色区分
- 没有内置管理员账号和自动管理员初始化
- 注册和登录接口公开
- `/api/auth/me` 以及其他所有未显式放行的请求都要求登录
- 查询用户时会过滤 `deleted = 1`，被删除的账号不能登录

### 首次使用

项目启动后没有预置账号，需要先调用注册接口创建第一个用户：

```json
{
  "userId": "alice",
  "password": "StrongPass123!"
}
```

## 统一响应格式

所有接口统一返回 SDK 中的 `com.sixdegrees.sdk.result.Result<T>`：

```json
{
  "code": 200,
  "data": {},
  "message": "操作成功"
}
```

规则：

- 成功：HTTP 状态码 `200`，`code = 200`，`message = 操作成功`
- 失败：HTTP 状态码与 `code` 一致，`message` 为错误信息
- 参数校验失败：`code = 400`，`data` 为字段错误映射
- 未认证或 Token 无效：`code = 401`，`data` 为 `{}`
- 用户 ID 重复：`code = 409`，`data` 为 `{}`
- 登录账号或密码错误：`code = 401`，`data` 为 `{}`

`Result` 位于 `sdk` 模块的 `result` 包；结果码枚举 `ResultCode` 位于 `sdk` 模块的 `enums` 包。由于 `enum` 是 Java 关键字，不能用作包名，所以文件夹命名为 `enums`。

| 枚举值 | code | 默认 message |
| --- | --- | --- |
| `SUCCESS` | 200 | 操作成功 |
| `BAD_REQUEST` | 400 | 请求参数错误 |
| `UNAUTHORIZED` | 401 | 未认证或令牌无效，请先登录 |
| `FORBIDDEN` | 403 | 权限不足 |
| `NOT_FOUND` | 404 | 资源不存在 |
| `METHOD_NOT_ALLOWED` | 405 | 请求方法不支持 |
| `CONFLICT` | 409 | 数据冲突 |
| `INTERNAL_ERROR` | 500 | 服务器内部错误 |

## 认证接口

### 注册

```http
POST /api/auth/register
Content-Type: application/json
```

```json
{
  "userId": "alice",
  "password": "StrongPass123!"
}
```

规则：

- `userId`：必填，最多 32 个字符，会去除首尾空格
- `password`：8–72 个字符，UTF-8 编码后不超过 72 字节
- 成功返回 `UserLoginDto`，不返回密码或密码哈希
- 同一 `userId` 重复注册返回 `409`

成功响应：

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "userId": "alice",
    "deleted": 1,
    "createTime": "2026-12-27T00:00:00Z",
    "updateTime": "2026-12-27T00:00:00Z"
  },
  "message": "操作成功"
}
```

### 登录

```http
POST /api/auth/login
Content-Type: application/json
```

```json
{
  "userId": "alice",
  "password": "StrongPass123!"
}
```

成功响应：

```json
{
  "code": 200,
  "data": {
    "token": "eyJhbGciOiJIUzI1NiJ9...",
    "tokenType": "Bearer",
    "expiresIn": 7200,
    "expiresAt": "2026-12-27T02:00:00Z",
    "user": {
      "id": 1,
      "userId": "alice",
      "deleted": 1,
      "createTime": "2026-12-27T00:00:00Z",
      "updateTime": "2026-12-27T00:00:00Z"
    }
  },
  "message": "操作成功"
}
```

### 当前用户

```http
GET /api/auth/me
Authorization: Bearer <token>
```

成功时 `data` 为 `UserLoginDto`；未携带 Token 或 Token 无效返回 `401`。

PowerShell 示例：

```powershell
$body = @{ userId = "alice"; password = "StrongPass123!" } | ConvertTo-Json

$login = Invoke-RestMethod -Method Post `
  -Uri "http://localhost:8080/api/auth/login" `
  -ContentType "application/json" `
  -Body $body

$headers = @{ Authorization = "Bearer $($login.data.token)" }
Invoke-RestMethod -Uri "http://localhost:8080/api/auth/me" -Headers $headers
```

## 环境要求

- JDK 8（项目以 Java 8 编译和运行）
- MySQL 8.x，默认连接本机 `127.0.0.1:3306`，数据库名 `six_degress`
- 无需预装 Maven：项目自带 Maven Wrapper（首次运行会下载 Maven 3.10.2）

## Lombok

项目在根 `pom.xml` 中引入 Lombok，版本由 Spring Boot 2.7.18 管理，当前为 `1.18.30`，各子模块自动继承该依赖。

已使用 Lombok 的典型场景：

- 实体类 `UserLogin`：`@Getter`、`@Setter`、`@NoArgsConstructor`
- 请求对象 `LoginRequest`、`RegisterRequest`：`@Data`
- DTO 和响应对象 `UserLoginDto`、`LoginResponse`：`@Getter`、`@AllArgsConstructor`
- 统一响应 `Result`：`@Getter`
- 结果码枚举 `ResultCode`：`@Getter`、`@RequiredArgsConstructor`
- Service、Controller、安全处理器：`@RequiredArgsConstructor` 构造器注入

Lombok 是编译期依赖，`starter` 的 Spring Boot 打包配置已将其排除，不会进入最终可执行 JAR。

IntelliJ IDEA 使用要求：

1. 安装或启用 Lombok 插件（2025.1 一般已内置）
2. 在 `Settings → Build, Execution, Deployment → Compiler → Annotation Processors` 中启用 **Enable annotation processing**
3. 执行 **Maven → Reload All Maven Projects**

## 快速开始

启动前请确保本地 MySQL 已启动，并且已经创建 `six_degress` 数据库和应用账号，具体配置见 [本地 MySQL 配置](#本地-mysql-配置)。

```powershell
# 编译、测试并打包
.\mvnw.cmd clean package

# 启动应用，默认端口 8080
java -jar .\starter\target\six-degrees-starter-0.0.1-SNAPSHOT.jar
```

也可以把根目录的 `pom.xml` 导入 IDE，然后运行 `starter` 模块中的 `com.sixdegrees.SixDegreesApplication`。

启动成功后，控制台会打印：

```text
Service URL  : http://localhost:8080
```

### 本地 MySQL 配置

默认数据源配置在 `starter/src/main/resources/application.yml` 中：

- 地址：`127.0.0.1:3306`
- 数据库：`six_degress`
- 默认应用账号：`sixdegrees`
- 默认应用密码：`SixDegrees@Local2026`
- 驱动：`com.mysql.cj.jdbc.Driver`
- 建表脚本：`starter/src/main/resources/schema.sql`

以上默认值只用于本地开发，生产环境必须通过环境变量覆盖。

首次使用本机 MySQL 时，需要先创建数据库和应用账号：

```sql
CREATE DATABASE IF NOT EXISTS six_degress
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'sixdegrees'@'localhost'
  IDENTIFIED BY 'SixDegrees@Local2026';
CREATE USER IF NOT EXISTS 'sixdegrees'@'127.0.0.1'
  IDENTIFIED BY 'SixDegrees@Local2026';

GRANT ALL PRIVILEGES ON six_degress.* TO 'sixdegrees'@'localhost';
GRANT ALL PRIVILEGES ON six_degress.* TO 'sixdegrees'@'127.0.0.1';
FLUSH PRIVILEGES;
```

应用启动时自动执行 `schema.sql` 创建 `tb_user_login`。该表已存在时不会重复创建。

可以通过环境变量覆盖连接：

```powershell
$env:MYSQL_URL = "jdbc:mysql://127.0.0.1:3306/six_degress?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&sslMode=DISABLED&allowPublicKeyRetrieval=true"
$env:MYSQL_USERNAME = "sixdegrees"
$env:MYSQL_PASSWORD = "ReplaceWithLocalDbPassword"

java -jar .\starter\target\six-degrees-starter-0.0.1-SNAPSHOT.jar
```

自动化测试启用 `test` profile，使用 H2 内存数据库，不依赖本地 MySQL。

## 自定义配置

```powershell
# JWT 密钥至少 32 字节，生产环境必须覆盖
$env:APP_JWT_SECRET = "replace-with-a-random-secret-of-at-least-32-bytes"

java -jar .\starter\target\six-degrees-starter-0.0.1-SNAPSHOT.jar
```

`application.yml` 中的 JWT 配置：

```yaml
app:
  security:
    jwt:
      secret: ${APP_JWT_SECRET:...}
      expiration: 2h
      issuer: six-degrees
```

| 配置项 | 说明 |
| --- | --- |
| `APP_JWT_SECRET` | HS256 密钥，至少 32 字节 |
| `MYSQL_URL` | JDBC 连接地址 |
| `MYSQL_USERNAME` | 数据库用户名 |
| `MYSQL_PASSWORD` | 数据库密码 |

## 目录结构

```text
SixDegress/
├─ pom.xml
├─ mvnw / mvnw.cmd
├─ entity/
│  └─ src/main/java/com/sixdegrees/entity/
│     └─ UserLogin.java
├─ mapper/
│  └─ src/main/java/com/sixdegrees/mapper/
│     └─ UserLoginMapper.java
├─ repository/
│  └─ src/main/java/com/sixdegrees/repository/
│     ├─ UserLoginRepository.java
│     └─ impl/
│        └─ UserLoginRepositoryImpl.java
├─ sdk/
│  └─ src/main/java/com/sixdegrees/sdk/
│     ├─ dto/
│     │  └─ UserLoginDto.java
│     ├─ enums/
│     │  └─ ResultCode.java
│     ├─ exception/
│     │  └─ UserAlreadyExistsException.java
│     ├─ request/
│     │  ├─ LoginRequest.java
│     │  └─ RegisterRequest.java
│     ├─ response/
│     │  └─ LoginResponse.java
│     ├─ result/
│     │  └─ Result.java
│     └─ service/
│        ├─ AuthService.java
│        └─ UserLoginService.java
├─ service/
│  └─ src/main/java/com/sixdegrees/service/
│     ├─ UserLoginServiceImpl.java
│     └─ security/UserLoginDetailsService.java
├─ web/
│  └─ src/main/java/com/sixdegrees/web/controller/
│     └─ AuthController.java
└─ starter/
   ├─ src/main/java/com/sixdegrees/
   │  ├─ SixDegreesApplication.java
   │  └─ starter/
   │     ├─ config/
   │     │  ├─ JwtProperties.java
   │     │  └─ StartupInfoPrinter.java
   │     ├─ security/
   │     │  ├─ AuthServiceImpl.java
   │     │  ├─ JwtService.java
   │     │  ├─ RestAccessDeniedHandler.java
   │     │  ├─ RestAuthenticationEntryPoint.java
   │     │  └─ SecurityConfig.java
   │     └─ web/GlobalExceptionHandler.java
   ├─ src/main/resources/
   │  ├─ application.yml
   │  └─ schema.sql
   └─ src/test/
      ├─ java/com/sixdegrees/UserLoginApiIntegrationTest.java
      └─ resources/
         ├─ application-test.yml
         └─ schema-test.sql
```

## 测试

```powershell
.\mvnw.cmd test
```

测试覆盖：

- `service` 模块（8 个单元测试）
  - `UserLoginServiceTest`：注册、密码加密、重复用户、参数校验、用户查询
  - `UserLoginDetailsServiceTest`：未分配角色的用户映射和不存在用户处理
- `starter` 模块覆盖 `UserLoginApiIntegrationTest`、`UserInfoApiIntegrationTest` 和 `FileApiIntegrationTest`
  - 未认证请求和非法 Token 返回 `401`
  - 注册 / 登录 / `/api/auth/me`
  - 重复注册返回 `409`
  - 非法注册参数返回 `400`
- 集成测试启用 `test` profile，使用 H2 内存数据库和 `schema-test.sql`

## 文档

- 完整初始化 SQL：[docs/database-init.sql](docs/database-init.sql)
- ER 图：[docs/er-diagram.md](docs/er-diagram.md)
- 完整接口文档：[docs/api.md](docs/api.md)
- 前端改造方案：[docs/frontend-refactor-plan.md](docs/frontend-refactor-plan.md)
- 文件系统设计文档：[design/file-system-design.md](design/file-system-design.md)
- 交易系统设计文档：[design/transaction-design.md](design/transaction-design.md)
- 评论系统设计文档：[design/comment-design.md](design/comment-design.md)

## 安全与生产建议

- 使用足够长的随机 `APP_JWT_SECRET`
- 不要使用仓库中的本地数据库默认密码
- 使用 HTTPS；如有跨域前端，按实际域名配置 CORS 白名单
- 当前 JWT 没有刷新、撤销或主动注销机制
- 文件中心支持上传、搜索、编辑、删除、在线播放和原生下载。见[访问票据与部署](docs/file-mvp.md)。购买权限保留服务接口，交易、评论和标签管理尚未接入。
