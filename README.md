# PMS 项目管理系统

内部项目 / 里程碑 / 时间轴管理系统。覆盖：项目管理（项目编号、名称查重、归档/恢复）、负责/参与/公开分类与标签、子项目排期、成员与权限、项目转让审批、里程碑与汇报、日～年连续缩放时间轴（滚轮 / 滑块 / 左键拖动平移）、节点卡片、附件、通知、项目留言、日志中心、统计看板、后台管理。

界面支持三套配色（靛青 / 松绿 / 赭石）与明暗两种模式，中英双语切换，并在页头提示新版本。

## 界面预览

| 工作台（负责 / 参与 / 公开分组，日～年连续缩放） | 项目详情抽屉 |
| --- | --- |
| ![工作台](docs/images/workspace.png) | ![项目详情](docs/images/project-drawer.png) |

| 统计看板 | 日志中心 |
| --- | --- |
| ![统计看板](docs/images/dashboard.png) | ![日志中心](docs/images/logs.png) |

## 技术栈

- 后端：Java 21、Spring Boot 3.3、Spring Security（Cookie Session + CSRF）、MyBatis-Plus、Flyway、PostgreSQL 16、Redis 7
- 前端：Vue 3 + TypeScript、Element Plus、Pinia、Vue Router、Vite、dayjs、vue-i18n
- 存储：任意 S3 兼容对象存储（默认 MinIO SDK），或本地文件系统（单机模式）
- 备份：`pg_dump` + `rclone` 同步 S3 附件；`STORAGE_TYPE=local` 时备份脚本只导出数据库，附件需按运维手册手动打包卷
- 部署：Docker Compose + Nginx（TLS、SPA 静态资源、`/api` 反向代理）

## 目录结构

```
backend/    Spring Boot 服务（含 Flyway 迁移、单元测试）
frontend/   Vue 3 SPA
deploy/     生产 compose、Nginx、备份/恢复、证书脚本
docs/       API、运维手册、UAT 清单
docker-compose.yml   本地开发基础设施（PostgreSQL / Redis / 可选 MinIO）
```

## 一键启动（推荐）

环境要求只有 Docker（含 Compose）。在项目根目录执行：

```bash
./start.sh
```

Windows PowerShell 也可双击/执行：

```powershell
.\start.ps1
```

首次启动会自动构建后端镜像与前端静态资源，并自动创建数据库、字典和管理员账号。启动完成后打开：

- 地址：**http://localhost:8088**
- 账号：**admin / Admin@12345**（首次登录必须修改密码）

修改代码后需要重建镜像时，加上构建参数（`./start.sh --build` 或 `.\start.ps1 -Build`），等价于：

```bash
docker compose up -d --build
```

常用命令：

```bash
docker compose ps                 # 查看状态
docker compose logs -f backend    # 查看后端日志
docker compose down               # 停止（保留数据）
docker compose down -v            # 停止并清空数据库与附件
```

自定义端口或管理员：在根目录创建 `.env`：

```env
APP_PORT=8088
BOOTSTRAP_ADMIN_PASSWORD=YourStrongPassword
```

> 一键启动使用本地附件存储；使用 MinIO/S3 可加 `--profile minio` 并设置 `STORAGE_TYPE=minio`。
>
> 如果之前启动过并修改过管理员密码，请使用修改后的密码；忘记密码时可执行 `docker compose down -v` 清空本地数据后重新启动。

## 本地开发（热更新）

以下方式用于改代码后热更新。请先执行 `docker compose down` 停掉一键启动的容器，避免数据库被同时写入。

### 环境要求

- JDK 21、Maven 3.9+（仓库自带 `backend/mvnw`，首次会下载 Maven）
- Node.js >= 20、pnpm >= 9
- Docker Desktop / Docker Engine（用于 PostgreSQL、Redis）

### 1. 启动基础设施

```bash
docker compose -p pmsdev up -d postgres redis
```

需要 MinIO 时（可选）：`docker compose -p pmsdev --profile minio up -d`。

### 2. 启动后端

```bash
cd backend
# 无对象存储时使用本地附件目录：
export STORAGE_TYPE=local
export STORAGE_LOCAL_DIR=./data/attachments
./mvnw spring-boot:run
```

Windows PowerShell：

```powershell
$env:STORAGE_TYPE="local"
$env:STORAGE_LOCAL_DIR=".\data\attachments"
.\mvnw.cmd spring-boot:run
```

后端默认连接 `localhost:5432`（pms/pms/pms）与 `localhost:6379`。Flyway 自动建表与初始化字典。

首次启动会按环境变量创建系统管理员：

- `BOOTSTRAP_ADMIN_USERNAME`（默认 `admin`）
- `BOOTSTRAP_ADMIN_PASSWORD`（默认 `Admin@12345`）
- 首次登录会被强制修改密码

### 3. 启动前端

```bash
cd frontend
pnpm install
pnpm dev
```

访问 http://localhost:8088 ，Vite 将 `/api` 代理到 `http://localhost:8080`。
开发端口与容器部署（Nginx 的 `APP_PORT`）保持一致，两者不要同时启动。
如后端端口不同：`VITE_API_TARGET=http://127.0.0.1:8081 pnpm dev`。

### 验证命令

```bash
cd frontend
pnpm typecheck
pnpm test
pnpm lint
pnpm build

cd ../backend
./mvnw test        # 单元测试 + 集成测试
./mvnw -DskipTests package
```

后端集成测试用 Testcontainers 自动拉起 PostgreSQL 与 Redis，需要本机 Docker 可用（CI 上开箱即用）。

**Windows 上 Testcontainers 连不上 Docker Desktop 时的备用方式**：手动起两个容器，让测试连接外部数据库。

```powershell
docker run -d --name pms-test-db -p 55432:5432 -e POSTGRES_PASSWORD=test -e POSTGRES_DB=pms postgres:16-alpine
docker run -d --name pms-test-redis -p 56379:6379 redis:7-alpine

cd backend
mvn test -Dpms.test.external=true `
  -Dspring.datasource.url=jdbc:postgresql://localhost:55432/pms `
  -Dspring.datasource.username=postgres -Dspring.datasource.password=test `
  -Dspring.data.redis.host=localhost -Dspring.data.redis.port=56379

docker rm -f pms-test-db pms-test-redis
```

## 生产部署

1. `cp deploy/.env.example deploy/.env`，修改所有密码/密钥。
2. 准备 TLS 证书到 `deploy/certs/fullchain.pem`、`deploy/certs/privkey.pem`；测试环境可执行 `deploy/scripts/gen-self-signed-cert.sh`。
3. 启动：

```bash
# 使用对象存储（MinIO/S3）
docker compose -f deploy/docker-compose.prod.yml --env-file deploy/.env --profile minio up -d --build

# 或单机本地附件存储（无需 MinIO）
STORAGE_TYPE=local docker compose -f deploy/docker-compose.prod.yml --env-file deploy/.env up -d --build
```

4. 访问 `https://<host>/`，使用 `deploy/.env` 中的管理员账号登录并立即改密。

详见 [docs/ops-manual.md](docs/ops-manual.md)。

## 权限模型（摘要）

| 角色 | 范围 | 能力 |
| --- | --- | --- |
| SYS_ADMIN | 全局 | 用户、字典、模板、参数、全部项目 |
| PROJECT_ADMIN | 全局 | 全部项目读写（不含系统管理） |
| 项目 OWNER | 单项目 | 全部项目操作、成员/负责人/归档 |
| 项目 MANAGER | 单项目 | 项目编辑、成员管理、节点创建/删除 |
| 项目 MEMBER | 单项目 | 查看；编辑/完成自己负责的节点汇报；上传附件 |
| 项目 VIEWER | 单项目 | 只读 |
| 公开项目 | 登录用户 | 可读 |

私有项目非成员统一返回 404，避免泄露存在性。

## 关键实现说明

- 日期统一使用 `LocalDate` / `dayjs(date, 'YYYY-MM-DD')`，不改用 `new Date('YYYY-MM-DD')`，避免时区偏移一天。
- 项目进度在节点新增、删除、状态变化时与节点变更同事务重算；`CANCELED` 节点不计入分母。
- 时间轴只取视野内交集项目与视野内节点，硬上限 200 项目 / 2000 节点，超出返回 `truncated=true`。
- 工作台把左右两侧收敛到同一份行模型（`boardRows.ts`）：左侧信息列与右侧轨道是同一个 flex 行的两段，左列 `position: sticky`，行高按行类型固定，滚动时不会错位；左列宽度 `clamp(320px, 32%, 560px)`，可拖拽并持久化。
- 子项目（`sub_projects`）是挂在项目下、只有名称与起止时间的轻量排期实体，独立于项目进度、成员与统计；时间轴以父项目类型色绘制区间条，与单日节点互补。
- 项目转让改为申请制：负责人发起（密码二次确认）→ 目标用户在通知中心接受/拒绝，结果双向通知；发起或接受会改变自身权限，必须校验当前密码，失败 5 次锁定 15 分钟。修改自己的项目角色/全局角色同样需要密码确认。
- 项目属性新增「变更记录」与「留言」：变更记录从 `audit_log.project_id` 归集负责人、成员权限与转让事件；留言支持项目可读用户发布、作者或管理者删除。统计看板新增当前用户可见项目的日志流。
- 新增日志中心（左侧图标栏「通知」下方）：统一 `audit_log` 的六类日志——系统、故障、告警、通知、项目、权限，支持按分类/项目/时间/关键字筛选；服务端按角色与项目可见性过滤（系统/故障仅系统管理员、通知仅本人、项目权限日志仅项目成员）。
- 筛选、视野、选中项目/节点全部镜像到 URL query，刷新与前进/后退可恢复。
- 附件下载经后端鉴权后流式返回，不发放对象存储预签名 URL。
- 节点与附件删除为软删除：数据行与存储对象都保留，打上 `deleted_at`，可从回收站恢复；所有查询默认排除已删除数据。
- 写操作记入 `audit_log`（操作者、动作、实体、前后值、请求 ID），独立事务写入，失败只记日志、不影响业务。
- 主题通过 `--pms-*` 语义令牌实现，组件内不写死颜色；`<html data-theme data-mode>` 切换并持久化到 localStorage。
- 界面文案走 vue-i18n：`zh-CN` 是事实来源，`en-US` 以它的类型约束，缺 key 会被类型检查拦下。
- 版本号由 Vite 通过 `virtual:pms-version` 虚拟模块注入（`define` 只在构建期替换，开发服务器不处理 `.vue` 里的标识符），后端 `GET /api/system/latest-release` 代理并缓存 GitHub 最新发布，查不到时静默降级。
- 工作台按当前用户与项目的关系分类：负责项目 / 参与项目 / 公开项目（新建项目不再填写目录，`project_folders` 仅为历史数据保留）；标签为自由输入，存 JSON 文本，并入 `search_text` 参与关键字搜索。

### 与最初计划的两点差异

1. **附件存储**：MinIO 官方公共镜像/二进制在当前网络环境已不可分发。因此保留 MinIO/S3 SDK 作为默认实现，同时增加 `STORAGE_TYPE=local` 文件系统后端，保证单机可部署；`deploy/docker-compose.prod.yml` 中 MinIO 改为可选 profile。
2. **创建者与负责人**：创建项目时选定的负责人获得 `OWNER` 成员角色；若创建者与负责人不同，创建者加入为 `MANAGER`，避免同一项目出现多个 OWNER 导致转让语义不清。

## V1 范围外

拖拽调整节点日期、节点依赖、审批流、工时、Excel 导入导出、邮件/企业微信推送。仅保留 `NotificationChannel` 接口与模板版本化作为扩展点。

## 版本记录

### v0.1.9

- 修复开发模式下登录后界面白屏：`define` 只在构建期替换，开发服务器不会替换 `.vue` 里的标识符，版本号经 `virtual:pms-version` 虚拟模块注入，开发与构建行为一致
- 主题菜单移除重复的「浅色模式 / 深色模式」两项，明暗切换统一由日/月按钮负责
- `start.ps1` / `start.sh` 增加 docker 可用性与引擎状态检查：Docker Desktop 安装或更新后旧终端 PATH 未刷新时，自动回退到常见安装路径，并给出明确提示，不再直接抛 `CommandNotFoundException`
- `start.ps1` 在 compose 失败时以非 0 退出码结束，不再出现「报错但显示成功」

### v0.1.8

- 时间轴「周」尺度刻度改为显示 ISO 周序号（如「第44周」，周一为一周起点）

### v0.1.7

- 新增项目编号 `code`（`PMS-YYYY-NNNNNN`），详情与搜索可见，创建后不可修改
- 活动项目名称唯一（忽略大小写与首尾空白），新建/改名重名时给出提示
- 归档项目可通过状态筛选「已归档」查看，并在项目详情抽屉恢复；恢复回到归档前状态
- 项目列表左侧不再显示项目编号与归档菜单，归档/恢复集中在详情抽屉
- 新建项目模板下拉新增「不适用模板」选项
- 字典管理：项目类型与节点类型均支持删除；被项目/节点引用时阻止删除并提示先停用
- 模板管理：支持删除模板；被项目引用时阻止；删除源模板保留克隆版本
- 新增 V9 迁移：项目编号、归档前状态与活动项目名称索引
- 修复转让接受时通知写入与外层事务的 PostgreSQL 自等待死锁
- 修复 PowerShell 启动/停止脚本在 Windows PowerShell 5.1 下中文解析失败（UTF-8 BOM）

### v0.1.6

- 时间轴缩放只保留 日 / 周 / 月 / 年 四档，移除「小时」与「季度」；视图按显示器宽度铺满，不再出现横向滚动条
- 缩放以鼠标所指日期为锚点（亚日精度），支持按住左键横向拖动平移；「今天」保持缩放与跨度不变并居中
- 工作台项目分类改为 负责项目 / 参与项目 / 公开项目，按当前用户与项目的关系分组；目录分组从看板移除
- 新建/编辑项目不再填写「目录」；项目列表返回当前用户的 `memberRole`
- 窗口或左列宽度变化时时间轴自动重新铺满

### v0.1.5

- 时间轴改为小时～年连续缩放：滚轮以鼠标所指日期为锚点缩放，工具栏提供滑块、加减按钮与六档快捷刻度，表头单位按可读列宽自动切换
- 删除日期范围选择器与「应用」按钮，视野跨度改由缩放推导；「今天」保持缩放与跨度不变，把今日置于图表区正中
- 后端时间轴视野上限从 1100 天提升到 4200 天（覆盖年刻度）
- 统计看板移除「项目日志」，负责人/成员/转让记录统一在日志中心「权限日志」查看；删除 `/dashboard/activities` 接口
- 修复自我更新用户信息/密码时与审计写入的数据库死锁（改为定向字段更新）

### v0.1.4

- 工作台外壳改为 VS Code 风格：左侧 48px 图标栏（工作台 / 统计看板 / 通知 / 日志），语言、主题、账户移至左下角；筛选条移入工作台，各路由顶栏高度一致
- 项目属性以抽屉展示，新增「变更记录」与「留言」；统计看板新增当前用户可见项目的日志流
- 项目转让改为申请制：发起与接受需密码二次确认，目标接受/拒绝后双向通知；修改自己的项目/全局角色同样需要密码，连续失败锁定 15 分钟
- 新增日志中心：系统 / 故障 / 告警 / 通知 / 项目 / 权限六类，支持分类、项目、时间、关键字筛选；服务端按角色与项目成员关系过滤
- 新增 V6 / V7 / V8 迁移：转让申请、审计按项目归集、日志分类与项目留言

### v0.1.3

- 项目下新增「子项目」：名称 + 起止时间的轻量排期项，独立于项目进度、成员与统计
- 看板项目行可直接新建子项目，展开后以区间条形展示；点击可编辑，支持删除
- 项目抽屉操作栏新增「新建子项目」
- 时间轴响应新增 `subProjects` 与 `canManage`；新增 `sub_projects` 表与 `SUBPROJECT_*` 审计
- 子项目上限 2000 条，超出计入 `truncated`

### v0.1.2

- 工作台重构为单一滚动看板：项目信息与甘特图共用行模型，行高严格对齐，左列宽度可拖拽
- 时间轴支持日 / 周 / 月 / 季四档尺度，项目条展示进度与逾期拖尾，节点可展开为独立行
- 项目按公开 / 私人分类，目录分组保留在分类内，两级分组均可折叠
- 节点卡片改为可折叠底栏（默认折叠），重要性阈值移到时间轴工具栏
- 后台管理入口移入系统管理员用户菜单
- 修复日期选择器在工具栏被撑满整行；压缩顶栏筛选行并统一圆角

### v0.1.1

- 品牌统一为 PMS
- 三套主题配色 × 明暗模式，页头可切换
- 中英双语（外壳、登录、修改密码已迁移，业务页面迁移中）
- 页头新增 GitHub 入口与版本升级提示
- 项目目录分组与项目标签
- 修复深色模式下时间轴周末底色仍为浅色的问题

### v0.1.0

- 修复节点文案乱码、人员选择 50 人上限、项目列表 200 条上限、节点取消入口、到期提醒漏发
- 新增 `audit_log` 与节点/附件软删除
- 补集成测试基线（8 个用例），并借此发现 `@MapperScan` 漏包导致的应用启动失败

## 文档

- [系统使用手册](docs/user-manual.md)
- [API 速查](docs/api.md)
- [运维手册](docs/ops-manual.md)
- [UAT 验收清单](docs/uat-checklist.md)
