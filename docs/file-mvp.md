# 文件管理、播放与下载

文件管理和票据申请使用登录 JWT。原生播放器与下载器通过独立的短期票据读取文件。

## 使用方式

下表请求带 `Authorization: Bearer <token>`，成功响应仍为 `Result<T>`。登录返回的 `user.id` 是数字主键，`user.userId` 是字符串登录账号。下表以数字主键 7 为例。

| 方法与路径 | 参数 | 成功响应的 data |
| --- | --- | --- |
| POST `/api/file/uploadFile` | multipart 表单，必填 file、userId、fileName、permission、filePrice，可选 description | fileId、fileName、fileStatus=0、createTime |
| POST `/api/file/searchFile` | 可省略请求体或传 JSON，见下文 | 仅含元数据的数组，无总数 |
| POST `/api/file/editFileInfo` | JSON 全量更新，必填 fileId、fileName、permission、filePrice，description 缺省或 null 清空 | 更新后的单条文件元数据 |
| DELETE `/api/file/deleteFile` | JSON 请求体 `{"fileId":42}` | null |

上传文件大小为 1 至 209715200 字节。上传的 userId 必须等于当前账号数字主键。文件名去掉首尾空格后 1 至 255 个字符，不含斜杠、反斜杠或控制字符。描述最多 512 个字符。价格为非负十进制，最多 16 位整数、2 位小数。权限 0 公开、1 仅好友、2 仅自己。传输完成后仍须查看状态，0 上传中、1 已完成、2 失败。

查询个人文件的示例请求如下。

```json
{"ownerId":7,"keyword":"报告","permission":2,"minPrice":0,"maxPrice":100,"fileStatus":1,"pageNum":1,"pageSize":10}
```

- 不传条件时，返回当前用户可见、上传完成的最新 10 条。按上传时间和文件 ID 双倒序，页码从 1 开始，页大小 1 至 50。关键词长 1 至 100，匹配名称或描述，百分号和下划线按原文匹配。价格范围含两端。
- 指定自己的 ownerId 可查看全部状态，并允许传 fileStatus。其他查询不能传 fileStatus。好友关系暂按任一方向存在记录判定。没有好友管理接口。
- 数组每项包含 fileId、fileName、description、fileSize、fileStatus、permission、filePrice、ownerId、fileView、fileDownload、createTime、updateTime 和 playable。不会返回存储位置、哈希或原始字节。
- 只有所有者可以编辑已完成文件，或删除任意状态的本人文件。删除保留快照，异步清理实际文件。相同内容可重传并生成新 ID。已存在的交易、评论（含逻辑删除）、标签关联会阻止删除。
- 格式或校验失败为 400，认证失败为 401，非所有者操作为 403，文件不存在为 404。重复内容、状态冲突和引用冲突为 409。JSON 写接口请求类型错误为 415。详见[文件设计](../design/file-system-design.md)第 7.3 至 7.6 节。

## 播放与下载

登录后向 `POST /api/file/playTicket` 或 `POST /api/file/downloadTicket` 发送 `{"fileId":42}`。成功时 data 包含 fileId、expiresAt（UTC）和 playUrl 或 downloadUrl。文件列表中的 playable 只表示已完成且容器格式在白名单内。

| 用途 | 返回链接 | 条件 |
| --- | --- | --- |
| 视频播放 | `/api/file/play/42?ticket=…` | 所有者、已购者或当前可见用户均可播放，含付费视频。按存储键识别 MP4、M4V、WebM、OGV、OGG、MOV，实际解码能力取决于浏览器 |
| 文件下载 | `/api/file/download/42?ticket=…` | 所有者和已购者可下载，其他用户仅限当前可见的免费文件。原始内容作为附件返回，使用当前文件名 |

GET 直接使用返回链接。每次请求都验证票据的用途、文件和账号，重新检查文件状态、权限与物理内容。两种票据不能互换，也不能充当登录 JWT。格式不支持返回 400，凭证失效 401，权限不足 403，文件或内容不存在 404，上传未就绪 409。播放会提供完整视频字节，不能作为付费内容防复制措施。

两条流均支持单段 Range。完整响应为 200，`Range: bytes=100-199` 等有效范围返回 206 和 Content-Range，越界返回 416 和 `bytes */总字节数`。不支持的多段及无法解析的请求按整文件处理。Web 层按 64 KiB 分块读取并关闭通道，传输期间不持有数据库事务，未增加播放和下载计数。

`FilePlaybackService` 和 `FileDownloadService` 共享 `FileDelivery`、一期可见性 SQL、`FileAccessPolicy` 和 `FileStorageService`。后续只需提供实现 `FilePurchasePermission.hasPurchased(viewerId, fileId)` 的 Spring Bean，依据该用户与该文件的成功购买记录授权。缺少实现时按未购买处理。不会查询交易表来放行，也不创建订单。

默认票据时长 `APP_FILE_ACCESS_TICKET_TTL=30m`。生产环境设置独立的 `APP_FILE_ACCESS_TICKET_SECRET`（至少 32 字节随机密钥）。本地留空时每次进程启动随机生成，重启使原链接失效。代理应透传 Range、禁用流缓存，日志应过滤 ticket 查询参数。请使用 HTTPS，避免向第三方分享临时链接。

## 服务复用与一致性

| 职责 | 入口与边界 |
| --- | --- |
| 协议 | FileController 只负责 HTTP 绑定、登录身份和关闭流。SDK 的 FileUploadService、FileQueryService、FileManagementService 可单独注入，不依赖 Spring Web |
| 权限 | FileAccessPolicy 解析账号并判断所有权。FileMapper.xml 的 visible 片段在数据库分页前约束可见性，metadata 片段统一投影 |
| 上传 | FileStorageService 隔离存储实现。LocalFileStorage 在数据库事务外分块暂存并计算 SHA-256。FileCatalog.register 用唯一索引处理并发，失败记录与新记录在同一事务内替换 |
| 写入 | FileCatalog 锁定基础行后校验所有权和状态。编辑只写四个业务字段。删除前使用 FileReferences 只读检查已部署的引用表，快照与两张文件表的删除同事务提交 |
| 后台处理 | FileFinalizeService 在提交后派发到有界线程池。仅将状态 0 转为 1 或 2，重复执行不会删除已完成内容。默认每分钟回收超过 10 分钟的未完成记录，并清理超过一天的暂存文件 |

## 部署与验证

- 应用启动使用 [Flyway V1](../starter/src/main/resources/db/migration/V1__initial_schema.sql)。在已有账号库上新增好友关系与文件三表，不创建交易、评论或标签表。已有旧文件表时先核对旧 deleted 标记，归档或迁移旧记录，不能把旧逻辑删除行当成可见文件。CREATE TABLE IF NOT EXISTS 不会自动迁移存量表。
- 迁移权限见[团队开发指南](development.md)。应用账号需要文件表读写权限，删除权限仅需 tb_file_basic 和 tb_file_info。快照表需插入权限，好友及已部署引用表需读权限。保留文件外键。
- 本地磁盘仅适用于单实例。APP_FILE_STORAGE_DIR 默认 file-data，必须与公开头像目录隔离。APP_FILE_MAX_SIZE 可调低业务上限。APP_FILE_STALE_TIMEOUT 默认为 10m。反向代理须允许 210 MB 请求体并转发 DELETE JSON。头像仍在读取字节前单独限制 5 MB。
- 删除清理失败可根据 tb_file_delete 核对快照并重试。当前无自动清理已删除文件快照的策略。部署到多实例前需要共享存储与跨实例任务协调。
- `mvn test` 包含 FileApiIntegrationTest。H2 测试阻塞执行队列以稳定复现竞态，真实异步链路使用 Vite、MySQL 和两个浏览器会话验证。测试覆盖非法参数、权限、状态回收、重复上传、删除重传、保留快照和引用回滚。
