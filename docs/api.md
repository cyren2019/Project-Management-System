# API 速查（V1）

所有接口前缀 `/api`。认证使用 HttpOnly 会话 Cookie（`PMS_SESSION`），写请求必须携带 CSRF Header。

## 认证与 CSRF

1. `GET /api/auth/csrf` → `{ token, headerName, parameterName }`，同时下发 `XSRF-TOKEN` Cookie。
2. 除 `GET/HEAD/OPTIONS` 外的请求携带 `X-XSRF-TOKEN: <token>`。
3. 登录：`POST /api/auth/login`，Body `{ username, password }`。
4. 首次登录/重置后 `mustChangePassword=true`，除 `/api/auth/**` 外的接口返回 `403 PASSWORD_CHANGE_REQUIRED`。
5. 修改密码：`POST /api/auth/change-password`，Body `{ oldPassword, newPassword }`。
6. 退出：`POST /api/auth/logout`。

错误响应为 RFC 7807 `application/problem+json`，包含 `code` 与可选 `fieldErrors`。

## 当前用户

- `GET /api/auth/me`
- `GET /api/users/lookup?keyword=` 用户选择器，按姓名/账号搜索，返回前 50 条
- `GET /api/users/lookup?ids=1,2,3` 按 id 批量回显已选人员，一次最多 200 个，不过滤状态
- `GET /api/dictionaries` 启用的项目/节点类型
- `GET /api/templates` 已发布模板与字段
- `GET /api/settings/public` 公开参数

## 项目

| 方法 | 路径 | 权限 |
| --- | --- | --- |
| GET | `/projects` | 登录；按可见性过滤 |
| POST | `/projects` | 登录；受 allow_user_create_project 限制 |
| GET | `/projects/{id}` | 可读 |
| PUT | `/projects/{id}` | OWNER/MANAGER/全局管理员；乐观锁 `version` |
| PATCH | `/projects/{id}/status` | OWNER/MANAGER；归档需 OWNER |
| POST | `/projects/{id}/archive` | OWNER/全局管理员 |
| POST | `/projects/{id}/transfer-owner` | OWNER/全局管理员 |

筛选参数：`keyword`（search_text ILIKE）、`type`、`status`、`filterFrom`、`filterTo`、`page`、`size`（默认 50，上限 200）、`includeArchived`。

成员：

- `GET /projects/{id}/members` 可读
- `POST /projects/{id}/members` 管理；Body `{ userId, projectRole }`
- `PATCH /projects/{id}/members/{userId}` 管理；Body `{ projectRole }`
- `DELETE /projects/{id}/members/{userId}` 管理

项目响应包含 `permissions`，前端据此显示按钮；服务端仍会独立校验。

## 里程碑

| 方法 | 路径 | 权限 |
| --- | --- | --- |
| GET | `/projects/{projectId}/milestones` | 可读 |
| POST | `/projects/{projectId}/milestones` | MANAGER+ |
| GET | `/milestones/{id}` | 可读 |
| PUT | `/milestones/{id}` | 管理者全量；节点负责人仅汇报字段 |
| PATCH | `/milestones/{id}/status` | 节点负责人/管理者；CANCELED 仅管理者 |
| DELETE | `/milestones/{id}` | MANAGER+ |
| GET | `/projects/{projectId}/recycle` | MANAGER+（回收站列表） |
| POST | `/milestones/{id}/restore` | MANAGER+（从回收站恢复） |

状态规则：`DONE` 写入 `completed_date`（缺省今天）；`PENDING/CANCELED` 清空；进度随事务重算。

删除为软删除：节点与其附件打上 `deleted_at`，数据行与存储对象都保留，可从回收站恢复；所有查询默认排除已删除节点。

## 子项目

| 方法 | 路径 | 权限 |
| --- | --- | --- |
| GET | `/projects/{projectId}/sub-projects` | 可读 |
| POST | `/projects/{projectId}/sub-projects` | MANAGER+ |
| PUT | `/sub-projects/{id}` | MANAGER+ |
| DELETE | `/sub-projects/{id}` | MANAGER+ |

子项目是只有名称与起止时间的轻量排期实体（`sub_projects`），不参与项目进度、成员与统计；`endDate` 不得早于 `startDate`，更新需带 `version`。删除为物理删除，仅保留 `SUBPROJECT_DELETED` 审计快照。

## 附件

- `POST /milestones/{id}/attachments`（multipart `file`）：节点负责人/管理者
- `GET /attachments/{id}/download`：可读，后端流式返回
- `DELETE /attachments/{id}`：管理者/节点负责人/上传者（软删除，存储对象保留）

限制：单文件 50MB；扩展名与 Tika 真实类型双重白名单（pdf/doc/docx/xls/xlsx/ppt/pptx/png/jpg/jpeg/txt/md/zip）。

## 审计

`audit_log` 记录操作者、动作、实体、前后值与请求 ID。写入使用独立事务，失败时只记日志、不影响业务操作。

覆盖范围：项目状态变更/归档/转让、成员增删改、节点建改删与状态变更、子项目建改删、附件删除。

## 时间轴

`GET /timeline?from=YYYY-MM-DD&to=YYYY-MM-DD&keyword=&type=&status=&filterFrom=&filterTo=`

返回 `rows[].project`（含 `canManage`）、`rows[].subProjects` 与 `rows[].milestones`，节点仅含视野内；子项目返回可见项目的全部区间，由前端按视野裁剪。上限 200 项目 / 2000 节点 / 2000 子项目，`truncated` 标记截断。视野跨度上限 1100 天，超出返回 400。

## 通知

- `GET /notifications?unreadOnly=&page=&size=`
- `GET /notifications/unread-count`
- `POST /notifications/{id}/read`
- `POST /notifications/read-all`

每日 08:00（Asia/Shanghai）扫描到期/逾期节点；`dedupe_key` 保证同一节点同一用户不重复提醒。

## 看板

`GET /dashboard/summary` 返回项目总数、进行中、已完成、`statusCounts`（按状态分布）、逾期节点、7/30 天到期、项目进度 Top20、逾期节点 Top50。逾期与到期节点的统计不计入已完成、已终止、已归档项目。

## 后台（仅 SYS_ADMIN）

- `/admin/users`：GET 列表、POST 创建、PATCH 编辑、POST `{id}/reset-password`
- `/admin/dictionaries`：GET、POST、PUT `{id}`
- `/admin/templates`：GET 列表、GET `{id}`、POST、PUT `{id}`、POST `{id}/clone`、POST `{id}/publish`
- `/admin/settings`：GET、PUT `{ allow_user_create_project, reminder_days }`

已发布模板不可修改，需克隆新版本；项目只能引用已发布模板。
