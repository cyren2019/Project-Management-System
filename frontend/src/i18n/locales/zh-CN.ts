/**
 * 中文文案是唯一事实来源：en-US.ts 以它的类型为准，缺 key 会被类型检查拦下。
 */
const zhCN = {
  app: {
    name: 'PMS',
    fullName: 'PMS 项目管理系统',
    tagline: '项目 · 里程碑 · 时间轴',
    version: '版本',
    latestVersion: '有新版本 v{version}',
    currentVersion: '当前版本 v{version}',
    theme: '主题',
    lightMode: '浅色模式',
    darkMode: '深色模式',
    switchToLight: '切换到浅色',
    switchToDark: '切换到深色',
    language: '语言',
    github: 'GitHub 仓库',
    themeIndigo: '靛青',
    themePine: '松绿',
    themeClay: '赭石'
  },
  common: {
    save: '保存',
    cancel: '取消',
    confirm: '确定',
    create: '新建',
    edit: '编辑',
    delete: '删除',
    close: '关闭',
    refresh: '刷新',
    search: '搜索',
    reset: '重置',
    clear: '清空',
    loading: '加载中',
    none: '无',
    all: '全部',
    yes: '是',
    no: '否',
    actions: '操作',
    name: '名称',
    description: '描述',
    status: '状态',
    type: '类型',
    owner: '负责人',
    members: '成员',
    createdAt: '创建时间',
    updatedAt: '更新时间',
    date: '日期',
    remark: '备注',
    enabled: '启用',
    disabled: '停用',
    count: '数量',
    saveSuccess: '已保存',
    deleteSuccess: '已删除',
    createSuccess: '已创建'
  },
  nav: {
    workspace: '工作台',
    dashboard: '统计看板',
    notifications: '通知',
    logs: '日志',
    admin: '后台管理',
    users: '用户管理',
    dictionaries: '字典管理',
    templates: '模板与字段',
    settings: '系统参数'
  },
  workspace: {
    searchPlaceholder: '搜索项目（任意字段值）',
    filterType: '项目类型',
    filterStatus: '项目状态',
    filterPeriod: '项目周期',
    filterStart: '筛选开始',
    filterEnd: '筛选结束',
    rangeSeparator: '至',
    clearFilters: '清空筛选'
  },
  project: {
    newProject: '新建项目',
    listTitle: '项目列表',
    listHint: '点击选中，详情查看',
    detail: '详情',
    empty: '没有符合条件的项目',
    loadMore: '加载更多（已显示 {shown} / 共 {total}）',
    loadMoreShort: '加载更多',
    private: '私有',
    overdue: '逾期',
    ungrouped: '未分组',
    folder: '目录',
    folderPlaceholder: '选择或输入新目录',
    tags: '标签',
    tagsPlaceholder: '输入后回车添加',
    tagsHint: '最多 {max} 个，每个不超过 {length} 字'
  },
  auth: {
    login: '登录',
    logout: '退出登录',
    username: '用户名',
    password: '密码',
    usernamePlaceholder: '请输入用户名',
    passwordPlaceholder: '请输入密码',
    loginSuccess: '登录成功',
    logoutFailed: '退出登录请求失败，本地会话已清除',
    changePassword: '修改密码',
    oldPassword: '原密码',
    newPassword: '新密码',
    confirmPassword: '确认新密码',
    oldPasswordPlaceholder: '请输入当前密码',
    newPasswordPlaceholder: '请输入新密码',
    confirmPasswordPlaceholder: '请再次输入新密码',
    passwordChanged: '密码已修改，请使用新密码登录',
    passwordMismatch: '两次输入的新密码不一致',
    passwordRule: '密码长度为 8-72 位',
    mustChangePassword: '首次登录或密码已重置，请先修改密码',
    firstLoginChangePassword: '首次登录请先修改密码',
    usernameRequired: '请输入用户名',
    passwordRequired: '请输入密码',
    oldPasswordRequired: '请输入原密码',
    newPasswordRequired: '请输入新密码',
    confirmRequired: '请再次输入新密码',
    saveNewPassword: '保存新密码',
    backToWorkspace: '返回工作台',
    passwordUpdated: '密码已更新',
    changePasswordHintMust: '首次登录或密码被重置后，需要先设置新密码才能继续使用系统。',
    changePasswordHint: '定期更换密码有助于保护账号安全。',
    tempPasswordNotice: '当前为临时密码状态',
    footNote: '内部系统，请使用管理员分配的账号登录'
  },
  labels: {
    projectStatus: {
      NOT_STARTED: '未开始',
      IN_PROGRESS: '进行中',
      COMPLETED: '已完成',
      TERMINATED: '已终止',
      ARCHIVED: '已归档'
    },
    milestoneStatus: {
      PENDING: '待完成',
      DONE: '已完成',
      CANCELED: '已取消'
    },
    projectRole: {
      OWNER: '负责人',
      MANAGER: '管理者',
      MEMBER: '成员',
      VIEWER: '只读'
    },
    globalRole: {
      SYS_ADMIN: '系统管理员',
      PROJECT_ADMIN: '项目管理员',
      USER: '普通用户'
    },
    fieldType: {
      TEXT: '单行文本',
      TEXTAREA: '多行文本',
      NUMBER: '数字',
      DATE: '日期',
      SELECT: '单选',
      MULTI_SELECT: '多选',
      USER: '用户'
    },
    notificationType: {
      PROJECT_MEMBER_ADDED: '加入项目',
      MILESTONE_ASSIGNED: '节点指派',
      MILESTONE_DUE_SOON: '即将到期',
      MILESTONE_OVERDUE: '节点逾期'
    },
    importance: {
      1: '低',
      2: '较低',
      3: '中',
      4: '较高',
      5: '高'
    }
  }
}

export type MessageSchema = typeof zhCN
export default zhCN
