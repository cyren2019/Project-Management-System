import type { MessageSchema } from './zh-CN'

const enUS: MessageSchema = {
  app: {
    name: 'PMS',
    fullName: 'PMS Project Management',
    tagline: 'Projects · Milestones · Timeline',
    version: 'Version',
    latestVersion: 'v{version} is available',
    currentVersion: 'Current version v{version}',
    theme: 'Theme',
    lightMode: 'Light',
    darkMode: 'Dark',
    switchToLight: 'Switch to light',
    switchToDark: 'Switch to dark',
    language: 'Language',
    github: 'GitHub repository',
    themeIndigo: 'Indigo',
    themePine: 'Pine',
    themeClay: 'Clay'
  },
  common: {
    save: 'Save',
    cancel: 'Cancel',
    confirm: 'Confirm',
    create: 'Create',
    edit: 'Edit',
    delete: 'Delete',
    close: 'Close',
    refresh: 'Refresh',
    search: 'Search',
    reset: 'Reset',
    clear: 'Clear',
    loading: 'Loading',
    none: 'None',
    all: 'All',
    yes: 'Yes',
    no: 'No',
    actions: 'Actions',
    name: 'Name',
    description: 'Description',
    status: 'Status',
    type: 'Type',
    owner: 'Owner',
    members: 'Members',
    createdAt: 'Created',
    updatedAt: 'Updated',
    date: 'Date',
    remark: 'Remark',
    enabled: 'Enabled',
    disabled: 'Disabled',
    count: 'Count',
    saveSuccess: 'Saved',
    deleteSuccess: 'Deleted',
    createSuccess: 'Created'
  },
  nav: {
    workspace: 'Workspace',
    dashboard: 'Dashboard',
    notifications: 'Notifications',
    logs: 'Logs',
    admin: 'Admin',
    users: 'Users',
    dictionaries: 'Dictionaries',
    templates: 'Templates',
    settings: 'Settings'
  },
  workspace: {
    searchPlaceholder: 'Search projects (any field)',
    filterType: 'Project type',
    filterStatus: 'Project status',
    filterPeriod: 'Project period',
    filterStart: 'From',
    filterEnd: 'To',
    rangeSeparator: 'to',
    clearFilters: 'Clear filters'
  },
  project: {
    newProject: 'New project',
    listTitle: 'Projects',
    listHint: 'Click to select, double-click for details',
    detail: 'Details',
    empty: 'No matching projects',
    loadMore: 'Load more ({shown} of {total} shown)',
    loadMoreShort: 'Load more',
    private: 'Private',
    overdue: 'Overdue',
    ungrouped: 'Ungrouped',
    folder: 'Folder',
    folderPlaceholder: 'Pick or type a new folder',
    tags: 'Tags',
    tagsPlaceholder: 'Type and press Enter',
    tagsHint: 'Up to {max} tags, {length} characters each'
  },
  auth: {
    login: 'Sign in',
    logout: 'Sign out',
    username: 'Username',
    password: 'Password',
    usernamePlaceholder: 'Enter your username',
    passwordPlaceholder: 'Enter your password',
    loginSuccess: 'Signed in',
    logoutFailed: 'Sign-out request failed; local session cleared',
    changePassword: 'Change password',
    oldPassword: 'Current password',    newPassword: 'New password',
    confirmPassword: 'Confirm new password',
    oldPasswordPlaceholder: 'Enter your current password',
    newPasswordPlaceholder: 'Enter a new password',
    confirmPasswordPlaceholder: 'Enter the new password again',
    passwordChanged: 'Password changed. Sign in with the new password.',
    passwordMismatch: 'The two passwords do not match',
    passwordRule: 'Password must be 8-72 characters',
    mustChangePassword: 'Please change your password before continuing',
    firstLoginChangePassword: 'Please change your password on first sign-in',
    usernameRequired: 'Enter your username',
    passwordRequired: 'Enter your password',
    oldPasswordRequired: 'Enter your current password',
    newPasswordRequired: 'Enter a new password',
    confirmRequired: 'Enter the new password again',
    saveNewPassword: 'Save new password',
    backToWorkspace: 'Back to workspace',
    passwordUpdated: 'Password updated',
    changePasswordHintMust: 'You must set a new password before using the system after first sign-in or a reset.',
    changePasswordHint: 'Changing your password regularly keeps the account safe.',
    tempPasswordNotice: 'You are using a temporary password',
    footNote: 'Internal system. Use the account assigned by your administrator.'
  },
  labels: {
    projectStatus: {
      NOT_STARTED: 'Not started',
      IN_PROGRESS: 'In progress',
      COMPLETED: 'Completed',
      TERMINATED: 'Terminated',
      ARCHIVED: 'Archived'
    },
    milestoneStatus: {
      PENDING: 'Pending',
      DONE: 'Done',
      CANCELED: 'Canceled'
    },
    projectRole: {
      OWNER: 'Owner',
      MANAGER: 'Manager',
      MEMBER: 'Member',
      VIEWER: 'Viewer'
    },
    globalRole: {
      SYS_ADMIN: 'System admin',
      PROJECT_ADMIN: 'Project admin',
      USER: 'Standard user'
    },
    fieldType: {
      TEXT: 'Single-line text',
      TEXTAREA: 'Multi-line text',
      NUMBER: 'Number',
      DATE: 'Date',
      SELECT: 'Single choice',
      MULTI_SELECT: 'Multiple choice',
      USER: 'User'
    },
    notificationType: {
      PROJECT_MEMBER_ADDED: 'Joined project',
      MILESTONE_ASSIGNED: 'Milestone assigned',
      MILESTONE_DUE_SOON: 'Due soon',
      MILESTONE_OVERDUE: 'Overdue'
    },
    importance: {
      1: 'Low',
      2: 'Low-medium',
      3: 'Medium',
      4: 'High-medium',
      5: 'High'
    }
  }
}

export default enUS
