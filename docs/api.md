# Six Degrees 接口文档

本文档根据当前仓库代码整理，覆盖后端已经实现的全部业务接口，包括认证、用户信息和[文件管理、播放与下载](file-mvp.md)。

- 技术栈：Java 8 / Spring Boot 2.7.18 / Spring Security + JWT
- 默认服务地址：`http://localhost:8080`
- 接口前缀：`/api`
- 鉴权方式：无状态 JWT，请求头 `Authorization: Bearer <token>`
- 相关数据表：`tb_user_login`（登录账号）、`tb_user_info`（用户资料）、`tb_user_friend` 和三张文件表
- 接口实现：[AuthController.java](../web/src/main/java/com/sixdegrees/web/controller/AuthController.java)、[UserInfoController.java](../web/src/main/java/com/sixdegrees/web/controller/UserInfoController.java)

## 1. 基本信息

| 项目 | 说明 |
| --- | --- |
| 服务地址 | `http://localhost:8080`（`server.port` 默认 `8080`） |
| 接口前缀 | `/api` |
| 数据格式 | 请求/响应使用 JSON；头像与文件上传使用 `multipart/form-data` |
| 字符编码 | UTF-8 |
| 身份认证 | JWT Bearer Token（HS256） |
| JWT 默认有效期 | 2 小时（`expiresIn = 7200`，单位秒） |
| 时间格式 | ISO 8601 UTC 字符串，例如 `2026-12-27T00:00:00Z` |

常用环境变量：

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `APP_FILE_ACCESS_TICKET_TTL` | 30m | 播放和下载票据的有效期 |
| `APP_FILE_ACCESS_TICKET_SECRET` | 启动时随机 | 独立于登录令牌的签名密钥，生产环境需配置至少 32 字节的随机密钥 |
| `APP_JWT_SECRET` | 本地开发默认密钥 | JWT 签名密钥，至少 32 字节，生产环境必须覆盖 |
| `APP_UPLOAD_DIR` | `uploads` | 上传图片的本地保存目录 |

## 2. 通用约定

### 2.1 请求约定

- JSON 接口请求头：

```http
Content-Type: application/json
Accept: application/json
```

- 需要登录的接口还必须携带：

```http
Authorization: Bearer <token>
```

- 字段名区分大小写；请求体中未定义的字段会被忽略，例如在 `editUserInfo` 中传 `userProfile` 不会生效。
- 调用注册、登录接口时不要携带旧的 `Authorization` 请求头；如果携带了无效的 Bearer Token，请求可能在进入 Controller 前就被 `401` 拒绝。
- 当前后端未配置 CORS，跨域前端需要通过同源代理（如 Vite dev proxy、Nginx 反向代理）访问。

### 2.2 统一响应结构

所有业务接口统一返回 `com.sixdegrees.sdk.result.Result<T>`：

```json
{
  "code": 200,
  "data": {},
  "message": "操作成功"
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `code` | number | 业务码，通常与 HTTP 状态码一致 |
| `data` | object / array / null | 业务数据 |
| `message` | string | 提示信息，成功时为 `操作成功` |

约定：

- 成功：HTTP 状态码 `200`，`code = 200`，`message = 操作成功`，`data` 为业务数据。
- 失败：由全局异常处理器处理的错误，HTTP 状态码与 `code` 一致，`data` 通常为 `{}`。
- 参数校验失败：HTTP `400`，`code = 400`，`message = 请求参数校验失败`，`data` 为 `字段名 -> 错误信息` 的映射。
- 前端判断请求成功时应同时检查 HTTP 状态码与 `code === 200`，不要把 `message` 作为程序判断条件。

> 注意：请求体不是合法 JSON、缺少请求体、路径不存在、请求方法不支持、未预期的 500 异常等没有被 `GlobalExceptionHandler` 显式处理的情况，会走 Spring Boot 默认错误处理，返回结构可能不是 `Result`。前端应以 HTTP 状态码做兜底处理。

### 2.3 错误码枚举

`com.sixdegrees.sdk.enums.ResultCode` 中定义的值：

| 枚举值 | code | 默认 message | 当前是否显式使用 |
| --- | --- | --- | --- |
| `SUCCESS` | 200 | 操作成功 | 是 |
| `BAD_REQUEST` | 400 | 请求参数错误 | 是 |
| `UNAUTHORIZED` | 401 | 未认证或令牌无效，请先登录 | 是 |
| `FORBIDDEN` | 403 | 权限不足 | 是 |
| `NOT_FOUND` | 404 | 资源不存在 | 否（枚举预留） |
| `METHOD_NOT_ALLOWED` | 405 | 请求方法不支持 | 否（枚举预留） |
| `CONFLICT` | 409 | 数据冲突 | 是 |
| `INTERNAL_ERROR` | 500 | 服务器内部错误 | 否（枚举预留） |

### 2.4 认证与权限

- JWT 使用 HS256 签名，默认签发方（`iss`）为 `six-degrees`，主题（`sub`）为用户登录账号 `userId`。
- 服务端无状态，不保存 Session、不使用 Cookie；没有 Refresh Token、Token 撤销或注销接口。
- 用户权限相同，不存在 `ADMIN` / `USER` 角色区分。
- 查询用户时会过滤 `deleted = 1`，被逻辑删除的账号不能登录。
- 注册和登录接口公开。播放和下载的 GET 请求凭对应访问票据授权，其余业务接口使用登录 JWT。

访问权限矩阵：

| 接口 | 未登录 | 已登录 |
| --- | --- | --- |
| `POST /api/auth/register` | 允许 | 允许 |
| `POST /api/auth/login` | 允许 | 允许 |
| `GET /api/auth/me` | 401 | 允许 |
| `GET /api/user-info/getUserInfo` | 401 | 允许（仅本人） |
| `POST /api/user-info/changeLoginPassword` | 401 | 允许（仅本人） |
| `POST /api/user-info/editUserInfo` | 401 | 允许（仅本人） |
| `POST /api/user-info/editUserProfile` | 401 | 允许（仅本人） |
| 文件管理与票据申请 | 401 | 按文件权限校验 |
| 播放、下载 GET | 需对应票据 | 需对应票据 |
| `GET /uploads/**` | 允许 | 允许 |

> 表中“允许”表示接口本身不额外限制账号状态；若账号已被逻辑删除，相关接口可能因查不到有效用户而返回 `401` 或 `400`。

### 2.5 字段格式说明

- 所有时间字段（`createTime`、`updateTime`、`expiresAt`）均为 ISO 8601 UTC 字符串，前端可用 `new Date(value).toLocaleString()` 展示。
- 注意区分两个 `userId`：
  - `UserLoginDto.userId`、登录/注册请求的 `userId`：**字符串**，登录账号。
  - `UserInfoResponse.userId`、上传头像表单的 `userId`、查询资料的 query 参数 `userId`：**数字**，`tb_user_login.id` 主键。
- `money` 为十进制金额数字，当前没有接口可以修改它。

## 3. 接口总览

| 方法 | 路径 | 权限 | 请求类型 | 说明 |
| --- | --- | --- | --- | --- |
| `POST` | `/api/auth/register` | 公开 | `application/json` | 注册用户 |
| `POST` | `/api/auth/login` | 公开 | `application/json` | 登录并获取 JWT |
| `GET` | `/api/auth/me` | 需登录 | - | 查询当前登录用户 |
| `GET` | `/api/user-info/getUserInfo?userId={id}` | 需登录 | query `userId` | 查询当前用户资料 |
| `POST` | `/api/user-info/changeLoginPassword` | 需登录 | `application/json` | 修改当前用户登录密码 |
| `POST` | `/api/user-info/editUserInfo` | 需登录 | `application/json` | 新建或编辑当前用户资料 |
| `POST` | `/api/user-info/editUserProfile` | 需登录 | `multipart/form-data` | 上传或更新当前用户头像 |
| `POST` | `/api/file/uploadFile` | 登录本人 | multipart | 单文件上传，先返回上传中 |
| `POST` | `/api/file/searchFile` | 需登录 | JSON 可空 | 可见范围内分页检索 |
| `POST` | `/api/file/editFileInfo` | 所有者 | JSON | 全量修改已完成文件的元数据 |
| `DELETE` | `/api/file/deleteFile` | 所有者 | JSON | 留存快照后删除 |
| `POST` | `/api/file/playTicket` | 需登录 | JSON | 申请播放链接 |
| `POST` | `/api/file/downloadTicket` | 需登录 | JSON | 申请下载链接 |
| `GET` | `/api/file/play/{fileId}` | 播放票据 | ticket 查询参数 | 视频流，支持单段 Range |
| `GET` | `/api/file/download/{fileId}` | 下载票据 | ticket 查询参数 | 附件流，支持单段 Range |
| `GET` | `/uploads/**` | 公开 | - | 访问已上传的图片等静态文件 |

## 4. 认证接口

### 4.1 注册

```http
POST /api/auth/register
Content-Type: application/json
```

权限：公开，不需要 Token。

请求体：

```json
{
  "userId": "alice",
  "password": "StrongPass123!"
}
```

| 字段 | 类型 | 必填 | 规则 |
| --- | --- | --- | --- |
| `userId` | string | 是 | 非空，最多 32 个字符；服务端去除首尾空格后保存 |
| `password` | string | 是 | 非空，8–72 个字符，UTF-8 编码后不超过 72 字节 |

说明：

- 密码使用 BCrypt 加密后存入 `tb_user_login.password`，响应中不会返回密码或密码哈希。
- 注册成功时 `deleted` 为 `1`（未删除）。
- 同一 `userId` 重复注册返回 `409`。
- 没有用户名、邮箱、角色等其他注册字段；项目启动时没有预置账号。

成功响应：HTTP `200`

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

参数校验失败：HTTP `400`

```json
{
  "code": 400,
  "data": {
    "userId": "userId 长度不能超过 32",
    "password": "password 长度需为 8-72 个字符"
  },
  "message": "请求参数校验失败"
}
```

密码 UTF-8 编码后超过 72 字节（例如包含较多中文）：HTTP `400`

```json
{
  "code": 400,
  "data": {},
  "message": "password UTF-8 编码后不能超过 72 字节"
}
```

用户 ID 重复：HTTP `409`

```json
{
  "code": 409,
  "data": {},
  "message": "用户ID已存在：alice"
}
```

常见字段校验消息：

| 字段 | 不满足条件时的消息 |
| --- | --- |
| `userId` | `userId 不能为空`、`userId 长度不能超过 32` |
| `password` | `password 不能为空`、`password 长度需为 8-72 个字符` |

### 4.2 登录

```http
POST /api/auth/login
Content-Type: application/json
```

权限：公开，不需要 Token。

请求体：

```json
{
  "userId": "alice",
  "password": "StrongPass123!"
}
```

| 字段 | 类型 | 必填 | 规则 |
| --- | --- | --- | --- |
| `userId` | string | 是 | 非空，最多 32 个字符；登录校验时会去除首尾空格 |
| `password` | string | 是 | 非空，最多 72 个字符；登录不强制最小长度，密码错误统一返回 `401` |

说明：

- 后端通过 `DaoAuthenticationProvider` 校验账号与 BCrypt 密码，并且只查询 `deleted = 1` 的账号。
- 用户不存在、密码错误、账号已逻辑删除，统一返回 `401`，`message` 为 `用户ID或密码错误`。
- 登录成功签发 HS256 JWT，`sub` 为 `userId`，`iss` 为 `six-degrees`。
- 默认有效期为 2 小时，可通过 `app.security.jwt.expiration` 调整；`expiresIn` 为有效秒数，`expiresAt` 为过期时间。

成功响应：HTTP `200`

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

登录失败：HTTP `401`

```json
{
  "code": 401,
  "data": {},
  "message": "用户ID或密码错误"
}
```

参数校验失败：HTTP `400`

```json
{
  "code": 400,
  "data": {
    "userId": "userId 不能为空",
    "password": "password 不能为空"
  },
  "message": "请求参数校验失败"
}
```

常见字段校验消息：

| 字段 | 不满足条件时的消息 |
| --- | --- |
| `userId` | `userId 不能为空`、`userId 长度不能超过 32` |
| `password` | `password 不能为空`、`password 长度不能超过 72 个字符` |

### 4.3 查询当前登录用户

```http
GET /api/auth/me
Authorization: Bearer <token>
```

权限：需要登录。

请求参数：无。

说明：

- 从 JWT 的 `sub` 取出当前登录账号，查询 `deleted = 1` 的用户并返回 `UserLoginDto`。
- 未携带 Token、Token 格式错误、签名无效或已过期，返回 `401`。
- 如果 Token 仍有效但账号已被逻辑删除，查询有效用户失败，同样返回 `401`。
- 响应不包含密码或密码哈希。

成功响应：HTTP `200`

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

未认证或 Token 无效：HTTP `401`

```json
{
  "code": 401,
  "data": {},
  "message": "未认证或令牌无效，请先登录"
}
```

## 5. 用户信息接口

以下接口全部需要登录，用户身份来自请求头 `Authorization: Bearer <token>` 对应的 `userId`。

### 5.1 修改登录密码

```http
POST /api/user-info/changeLoginPassword
Content-Type: application/json
Authorization: Bearer <token>
```

权限：需要登录，只能修改当前登录用户自己的密码。

请求体（字段结构与登录请求相同）：

```json
{
  "userId": "alice",
  "password": "NewStrongPass123!"
}
```

| 字段 | 类型 | 必填 | 规则 |
| --- | --- | --- | --- |
| `userId` | string | 是 | 当前登录账号（不是数字主键），必须与 Token 对应用户一致 |
| `password` | string | 是 | **新密码**，8–72 个字符，UTF-8 编码后不超过 72 字节 |

说明：

- 请求体里的 `password` 是新密码，不需要传旧密码，也没有确认密码字段。
- `userId` 与当前登录用户不一致时返回 `403`。
- 新密码经 BCrypt 加密后更新，`updateTime` 会刷新；响应中不包含密码。
- 密码修改成功后，旧密码不能再登录，新密码可以登录。
- 由于 JWT 是无状态的，密码修改不会使已签发的 Token 立即失效，旧 Token 在过期前仍可用；如需立即失效，需要前端清除本地 Token 或后续引入 Token 版本/撤销机制。

成功响应：HTTP `200`

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "userId": "alice",
    "deleted": 1,
    "createTime": "2026-12-27T00:00:00Z",
    "updateTime": "2026-12-27T00:20:00Z"
  },
  "message": "操作成功"
}
```

`userId` 与当前登录用户不一致：HTTP `403`

```json
{
  "code": 403,
  "data": {},
  "message": "userId 与当前登录用户不一致"
}
```

新密码长度不足：HTTP `400`

```json
{
  "code": 400,
  "data": {},
  "message": "password 长度不能少于 8"
}
```

新密码 UTF-8 编码后超过 72 字节：HTTP `400`

```json
{
  "code": 400,
  "data": {},
  "message": "password UTF-8 编码后不能超过 72 字节"
}
```

参数校验失败（如未传 `password`）：HTTP `400`，`data` 为字段错误映射，`message` 为 `请求参数校验失败`。常见字段校验消息：

| 字段 | 不满足条件时的消息 |
| --- | --- |
| `userId` | `userId 不能为空`、`userId 长度不能超过 32` |
| `password` | `password 不能为空`、`password 长度不能超过 72 个字符` |

未认证或 Token 无效：HTTP `401`，响应同 4.3。

### 5.2 新建或编辑用户资料

```http
POST /api/user-info/editUserInfo
Content-Type: application/json
Authorization: Bearer <token>
```

权限：需要登录，只能操作当前登录用户自己的资料。

请求体：

```json
{
  "userName": "Alice",
  "userGender": 1,
  "userSignature": "hello"
}
```

| 字段 | 类型 | 必填 | 规则 |
| --- | --- | --- | --- |
| `userName` | string | 是 | 非空，最多 32 个字符 |
| `userGender` | number | 是 | 只能是 `0`（男性）、`1`（女性）、`2`（神秘性别） |
| `userSignature` | string | 否 | 最多 128 个字符 |

说明：

- 不需要传 `userId`，接口始终操作当前登录用户的资料；多余字段会被忽略。
- 当前用户在 `tb_user_info` 中没有记录时，会新建一条资料记录：
  - `userName`、`userGender`、`userSignature` 使用请求中的值；
  - `userProfile` 初始为 `""`；
  - `money` 初始为 `0`；
  - `createTime`、`updateTime` 由数据库/服务端生成。
- 已有资料记录时，只更新 `userName`、`userGender`、`userSignature` 和 `updateTime`，不会修改 `userProfile`、`money`、`userId`、`id`。
- `userSignature` 省略或传 `null` 时，该字段会被写为 `null`（不是保留原值）；编辑其他字段时若想保留签名，请把原签名一并回传。
- 头像不能通过本接口修改，只能通过 5.3 的头像上传接口修改。
- `userName` 没有唯一性约束，不同账号可以重名。

成功响应：HTTP `200`

以下示例为新建资料并返回的结果（`userProfile` 仍为空字符串）：

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "userId": 1,
    "userName": "Alice",
    "userGender": 1,
    "userSignature": "hello",
    "userProfile": "",
    "money": 0,
    "createTime": "2026-12-27T00:00:00Z",
    "updateTime": "2026-12-27T00:00:00Z"
  },
  "message": "操作成功"
}
```

> 响应中的 `userId` 是 `tb_user_login.id` 数字主键，不是登录账号字符串。

参数校验失败：HTTP `400`

```json
{
  "code": 400,
  "data": {
    "userName": "userName 不能为空",
    "userGender": "userGender 只能是 0、1 或 2"
  },
  "message": "请求参数校验失败"
}
```

常见字段校验消息：

| 字段 | 不满足条件时的消息 |
| --- | --- |
| `userName` | `userName 不能为空`、`userName 长度不能超过 32` |
| `userGender` | `userGender 不能为空`、`userGender 只能是 0、1 或 2` |
| `userSignature` | `userSignature 长度不能超过 128` |

未认证或 Token 无效：HTTP `401`，响应同 4.3。

### 5.3 上传或更新头像

```http
POST /api/user-info/editUserProfile
Content-Type: multipart/form-data
Authorization: Bearer <token>
```

权限：需要登录，只能上传当前登录用户自己的头像。

表单字段：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `image` | file | 是 | 图片文件，`Content-Type` 需为 `image/jpeg`、`image/jpg`、`image/png`、`image/gif`、`image/webp` 之一，且文件内容需与格式匹配 |
| `userId` | number | 是 | 当前登录用户在 `tb_user_login` 中的**数字主键 `id`**，取自登录响应 `data.user.id`，不是字符串账号 `data.user.userId` |

说明：

- 请求参数里的数字 `userId` 必须与当前 Token 对应用户的主键一致，否则返回 `403`。
- 支持的图片格式：JPEG、PNG、GIF、WEBP；服务端会同时校验 MIME 类型和文件头（魔数），不符合时返回 `400`。
- 头像读取前显式限制为 5 MB。通用文件接口为 200 MB，整个 multipart 请求上限为 210 MB。
- 图片保存到 `{app.upload.dir}/avatars/`（默认 `uploads/avatars/`），文件名为去掉连字符的 UUID 加扩展名（`jpg`、`png`、`gif`、`webp`）。
- 返回的 `userProfile` 是**相对路径**，格式为 `/uploads/avatars/<文件名>`，前端展示时需要拼接后端地址或通过代理访问。
- 当前用户没有 `tb_user_info` 记录时，会先创建默认资料再写入头像：`userName` 为数字 `userId` 的字符串形式、`userGender = 2`（神秘性别）、`userSignature = 伟大无需多言`、`money = 0`。
- 已有资料记录时，只更新 `userProfile` 和 `updateTime`。
- 上传新头像不会删除磁盘上的旧头像文件。
- 成功响应返回完整的 `UserInfoResponse`，前端应使用返回值整体刷新资料展示。

成功响应：HTTP `200`

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "userId": 1,
    "userName": "Alice",
    "userGender": 1,
    "userSignature": "hello",
    "userProfile": "/uploads/avatars/9a8b7c6d5e4f3a2b1c0d9e8f7a6b5c4d.png",
    "money": 0,
    "createTime": "2026-12-27T00:00:00Z",
    "updateTime": "2026-12-27T00:10:00Z"
  },
  "message": "操作成功"
}
```

`userId` 与当前登录用户不一致：HTTP `403`

```json
{
  "code": 403,
  "data": {},
  "message": "userId 与当前登录用户不一致"
}
```

常见错误（均为 HTTP `400`）：

| `message` | 触发场景 |
| --- | --- |
| `缺少必要的请求参数` | 缺少 `image` 或 `userId` 表单字段 |
| `图片文件不能为空` | 上传的 `image` 内容为 0 字节 |
| `仅支持 JPEG、PNG、GIF、WEBP 格式的图片` | `image` 的 `Content-Type` 不在白名单内或缺失 |
| `图片文件内容与格式不匹配` | 文件内容与声明的图片格式不符（文件头校验失败） |
| `图片文件大小不能超过 5MB` | 单个头像超过 5 MB |

错误响应示例：

```json
{
  "code": 400,
  "data": {},
  "message": "仅支持 JPEG、PNG、GIF、WEBP 格式的图片"
}
```

未认证或 Token 无效：HTTP `401`，响应同 4.3。

前端 `FormData` 示例：

```js
const form = new FormData()
form.append('image', file)
form.append('userId', loginUser.id) // 数字主键，来自 data.user.id

await fetch('/api/user-info/editUserProfile', {
  method: 'POST',
  headers: {
    Authorization: `Bearer ${token}`
    // 不要手动设置 Content-Type，浏览器会自动生成 boundary
  },
  body: form
})
```

### 5.4 获取用户资料

```http
GET /api/user-info/getUserInfo?userId=1
Authorization: Bearer <token>
```

权限：需要登录，只能查询当前登录用户自己的资料。

Query 参数：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `userId` | number | 是 | 当前登录用户在 `tb_user_login` 中的**数字主键 `id`**，取自登录响应 `data.user.id`，不是字符串账号 `data.user.userId`；必须与 Token 用户一致 |

说明：

- 数字 `userId` 与当前 Token 对应的用户主键不一致时返回 `403`。
- 按 `userId` 查询 `tb_user_info`；当前用户没有资料记录时，会先用 `UserInfo.newUserInfo` 创建默认资料再返回：
  - `userName` 为数字 `userId` 的字符串形式；
  - `userGender = 2`（神秘性别）；
  - `userSignature = 伟大无需多言`；
  - `userProfile = ""`；
  - `money = 0`。
- 已有资料记录时直接返回当前资料，不修改数据。
- 成功响应返回完整的 `UserInfoResponse`，结构同 5.2。
- 缺少 `userId` 参数返回 `400`，`message` 为 `缺少必要的请求参数`。

成功响应（资料记录不存在、自动创建默认资料时）：HTTP `200`

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "userId": 1,
    "userName": "1",
    "userGender": 2,
    "userSignature": "伟大无需多言",
    "userProfile": "",
    "money": 0,
    "createTime": "2026-12-27T00:00:00Z",
    "updateTime": "2026-12-27T00:00:00Z"
  },
  "message": "操作成功"
}
```

`userId` 与当前登录用户不一致：HTTP `403`

```json
{
  "code": 403,
  "data": {},
  "message": "userId 与当前登录用户不一致"
}
```

未认证或 Token 无效：HTTP `401`，响应同 4.3。

### 5.5 文件管理

文件接口的参数、权限、返回值和部署说明见 [文件管理、播放与下载](file-mvp.md)。

## 6. 静态资源访问

```http
GET /uploads/**
```

- 权限：公开，不需要 Token。
- 用于访问通过头像上传接口保存的图片，例如 `GET /uploads/avatars/9a8b7c6d5e4f3a2b1c0d9e8f7a6b5c4d.png`。
- 该路径直接返回文件内容（如 `image/png`），**不是 `Result` 结构**。
- 映射目录由 `app.upload.dir` 配置，默认是应用工作目录下的 `uploads/`。
- 因为 `/uploads/**` 无需登录即可访问，不要上传敏感图片。

## 7. 数据模型

### 7.1 UserLoginDto

```json
{
  "id": 1,
  "userId": "alice",
  "deleted": 1,
  "createTime": "2026-12-27T00:00:00Z",
  "updateTime": "2026-12-27T00:00:00Z"
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | number | `tb_user_login` 主键 |
| `userId` | string | 登录账号（业务用户标识） |
| `deleted` | number | `0` 已删除，`1` 未删除 |
| `createTime` | string | 创建时间 |
| `updateTime` | string | 最后更新时间 |

响应中不会返回密码或密码哈希。

### 7.2 LoginResponse

登录成功的 `data`：

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresIn": 7200,
  "expiresAt": "2026-12-27T02:00:00Z",
  "user": {}
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `token` | string | JWT 字符串 |
| `tokenType` | string | 固定为 `Bearer` |
| `expiresIn` | number | 有效秒数，默认 `7200` |
| `expiresAt` | string | 过期时间，ISO 8601 UTC |
| `user` | object | `UserLoginDto` |

### 7.3 RegisterRequest / LoginRequest

```json
{
  "userId": "alice",
  "password": "StrongPass123!"
}
```

| 字段 | 类型 | 注册接口规则 | 登录 / 修改密码接口规则 |
| --- | --- | --- | --- |
| `userId` | string | 非空，最多 32 个字符，保存时去除首尾空格 | 非空，最多 32 个字符，校验时去除首尾空格 |
| `password` | string | 非空，8–72 个字符，UTF-8 编码后不超过 72 字节 | 非空，最多 72 个字符（修改密码时新密码还需 8 位以上且 UTF-8 不超过 72 字节） |

### 7.4 UserInfoRequest

```json
{
  "userName": "Alice",
  "userGender": 1,
  "userSignature": "hello"
}
```

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `userName` | string | 是 | 用户名，非空，最多 32 个字符 |
| `userGender` | number | 是 | `0` 男性、`1` 女性、`2` 神秘性别 |
| `userSignature` | string | 否 | 用户签名，最多 128 个字符 |

### 7.5 UserInfoResponse

```json
{
  "id": 1,
  "userId": 1,
  "userName": "Alice",
  "userGender": 1,
  "userSignature": "hello",
  "userProfile": "/uploads/avatars/9a8b7c6d5e4f3a2b1c0d9e8f7a6b5c4d.png",
  "money": 0,
  "createTime": "2026-12-27T00:00:00Z",
  "updateTime": "2026-12-27T00:10:00Z"
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | number | `tb_user_info` 主键 |
| `userId` | number | 关联的 `tb_user_login.id`，不是登录账号字符串 |
| `userName` | string | 用户名 |
| `userGender` | number | `0` 男性、`1` 女性、`2` 神秘性别 |
| `userSignature` | string \| null | 用户签名 |
| `userProfile` | string | 头像相对路径；新建文本资料但尚未上传头像时为空字符串 `""` |
| `money` | number | 用户资产（十进制金额），默认 `0`；当前没有接口可修改 |
| `createTime` | string | 创建时间 |
| `updateTime` | string | 最后更新时间 |

### 7.6 用户性别枚举

| code | 含义 |
| --- | --- |
| `0` | 男性 |
| `1` | 女性 |
| `2` | 神秘性别 |

### 7.7 TypeScript 类型参考

```ts
export interface Result<T> {
  code: number
  data: T
  message: string
}

export interface UserLoginDto {
  id: number
  userId: string
  deleted: 0 | 1
  createTime: string
  updateTime: string
}

export interface RegisterRequest {
  userId: string
  password: string
}

export interface LoginRequest {
  userId: string
  password: string
}

export interface LoginResponse {
  token: string
  tokenType: 'Bearer'
  expiresIn: number
  expiresAt: string
  user: UserLoginDto
}

export interface UserInfoRequest {
  userName: string
  userGender: 0 | 1 | 2
  userSignature?: string | null
}

export interface UserInfoResponse {
  id: number
  userId: number
  userName: string
  userGender: 0 | 1 | 2
  userSignature: string | null
  userProfile: string
  money: number
  createTime: string
  updateTime: string
}

export interface FieldErrors {
  [field: string]: string
}
```

## 8. 常见错误信息汇总

以下错误均由后端统一包装为 `Result`，HTTP 状态码与 `body.code` 一致：

| HTTP | code | message | 触发场景 |
| --- | --- | --- | --- |
| 400 | 400 | `请求参数校验失败` | `@Valid` 字段校验失败，`data` 为字段错误映射 |
| 400 | 400 | `缺少必要的请求参数` | 头像上传缺少 `image` 或 `userId`，或 `getUserInfo` 缺少 query `userId` |
| 400 | 400 | `上传文件大小超出限制` | 上传文件超过大小限制 |
| 400 | 400 | `图片文件不能为空` | 上传的图片内容为空 |
| 400 | 400 | `仅支持 JPEG、PNG、GIF、WEBP 格式的图片` | 图片 Content-Type 不在白名单内 |
| 400 | 400 | `图片文件内容与格式不匹配` | 图片文件头与声明格式不符 |
| 400 | 400 | `password 长度不能少于 8` | 修改密码时新密码少于 8 个字符 |
| 400 | 400 | `password UTF-8 编码后不能超过 72 字节` | 密码字符数合规但 UTF-8 字节数超过 72 |
| 400 | 400 | `用户不存在：<userId>` | Token 有效但对应账号已不存在或已被逻辑删除 |
| 401 | 401 | `未认证或令牌无效，请先登录` | 未携带 Token、Token 格式错误、签名无效或过期 |
| 401 | 401 | `用户ID或密码错误` | 登录失败（用户不存在、密码错误、账号已删除），或 `/api/auth/me` 查不到有效用户 |
| 403 | 403 | `userId 与当前登录用户不一致` | 修改密码 / 上传头像 / 查询资料时传入的 `userId` 不是当前用户 |
| 403 | 403 | `权限不足` | Spring Security 拒绝访问（`RestAccessDeniedHandler`） |
| 409 | 409 | `用户ID已存在：<userId>` | 注册的 `userId` 已存在 |

前端处理建议：

- `400`：优先展示 `message`；如果 `data` 是字段映射，则按字段展示错误。
- `401`：清除本地 Token 并跳转登录页。
- `403`：提示用户只能访问或操作自己的数据。
- `409`：提示登录账号已存在，请更换 `userId`。
- 网络错误、CORS 错误、JSON 解析失败、未预期异常可能不是 `Result` 结构，应按 HTTP 状态统一兜底。

## 9. 调用示例

### 9.1 PowerShell 完整流程

```powershell
$baseUrl = "http://localhost:8080"

# 1. 注册
$registerBody = @{ userId = "alice"; password = "StrongPass123!" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "$baseUrl/api/auth/register" `
  -ContentType "application/json" -Body $registerBody

# 2. 登录获取 Token
$loginBody = @{ userId = "alice"; password = "StrongPass123!" } | ConvertTo-Json
$login = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/auth/login" `
  -ContentType "application/json" -Body $loginBody
$headers = @{ Authorization = "Bearer $($login.data.token)" }

# 3. 查询当前登录用户
Invoke-RestMethod -Uri "$baseUrl/api/auth/me" -Headers $headers

# 4. 新建或编辑用户资料
$infoBody = @{ userName = "Alice"; userGender = 1; userSignature = "hello" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "$baseUrl/api/user-info/editUserInfo" `
  -Headers $headers -ContentType "application/json" -Body $infoBody

# 5. 上传或更新头像（PowerShell 5.1 使用 curl.exe 发送 multipart）
$numericUserId = $login.data.user.id
curl.exe -X POST "$baseUrl/api/user-info/editUserProfile" `
  -H "Authorization: Bearer $($login.data.token)" `
  -F "image=@C:\path\to\avatar.png;type=image/png" `
  -F "userId=$numericUserId"

# 6. 修改登录密码
$passwordBody = @{ userId = "alice"; password = "NewStrongPass123!" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "$baseUrl/api/user-info/changeLoginPassword" `
  -Headers $headers -ContentType "application/json" -Body $passwordBody

# 7. 查询当前登录用户资料（进入主页时调用，userId 为数字主键）
Invoke-RestMethod -Uri "$baseUrl/api/user-info/getUserInfo?userId=$($login.data.user.id)" `
  -Headers $headers
```

### 9.2 curl 头像上传

```bash
curl -X POST "http://localhost:8080/api/user-info/editUserProfile" \
  -H "Authorization: Bearer <token>" \
  -F "image=@/path/to/avatar.png;type=image/png" \
  -F "userId=1"
```

### 9.3 前端 fetch 示例

```js
async function changePassword(userId, newPassword, token) {
  const response = await fetch('/api/user-info/changeLoginPassword', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
      Authorization: `Bearer ${token}`
    },
    body: JSON.stringify({ userId, password: newPassword })
  })

  const result = await response.json()

  if (!response.ok || result.code !== 200) {
    throw new Error(result.message || '修改密码失败')
  }

  return result.data
}
```

## 10. 实现说明与已知限制

- `getUserInfo` 在资料记录不存在时会自动创建默认资料，因此该 GET 请求可能产生一次数据写入。
- 当前没有修改 `money` 的接口，也没有交易、评论、标签管理接口；相关表结构见 `docs/database-init.sql`，但尚未暴露 API。
- 没有角色和管理员权限区分，所有登录用户权限相同。
- 没有退出登录、刷新 Token 或撤销 Token 的服务端接口；退出登录只需前端清除本地 Token。
- 修改密码不会使旧 JWT 立即失效，旧 Token 在过期前仍可通过签名校验。
- 头像保存在本地磁盘，不删除旧文件，多实例部署时文件不共享；后续需要接入对象存储和旧文件清理。
- `/uploads/**` 无需登录即可访问。
- 后端未配置 CORS，跨域访问需要通过代理解决。
- 请求体 JSON 解析失败、缺少请求体、404、405 和未预期异常没有专门的 `Result` 处理，可能返回 Spring Boot 默认错误结构。

## 11. 代码对照

| 内容 | 位置 |
| --- | --- |
| 认证接口 | [AuthController.java](../web/src/main/java/com/sixdegrees/web/controller/AuthController.java) |
| 用户信息接口 | [UserInfoController.java](../web/src/main/java/com/sixdegrees/web/controller/UserInfoController.java) |
| 注册 / 登录 / 修改密码实现 | [UserLoginServiceImpl.java](../service/src/main/java/com/sixdegrees/service/UserLoginServiceImpl.java) |
| 登录签发 JWT | [AuthServiceImpl.java](../starter/src/main/java/com/sixdegrees/starter/security/AuthServiceImpl.java)、[JwtService.java](../starter/src/main/java/com/sixdegrees/starter/security/JwtService.java) |
| 用户资料实现 | [UserInfoServiceImpl.java](../service/src/main/java/com/sixdegrees/service/UserInfoServiceImpl.java) |
| 头像存储与校验 | [ImageStorageService.java](../service/src/main/java/com/sixdegrees/service/storage/ImageStorageService.java) |
| 全局异常处理 | [GlobalExceptionHandler.java](../starter/src/main/java/com/sixdegrees/starter/web/GlobalExceptionHandler.java) |
| 安全与放行规则 | [SecurityConfig.java](../starter/src/main/java/com/sixdegrees/starter/security/SecurityConfig.java) |
| 统一响应与错误码 | [Result.java](../sdk/src/main/java/com/sixdegrees/sdk/result/Result.java)、[ResultCode.java](../sdk/src/main/java/com/sixdegrees/sdk/enums/ResultCode.java) |
| 请求 / 响应模型 | [sdk/src/main/java/com/sixdegrees/sdk](../sdk/src/main/java/com/sixdegrees/sdk) |
| 上传配置 | [application.yml](../starter/src/main/resources/application.yml) |
