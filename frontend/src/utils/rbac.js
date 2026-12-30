export const ROLES = {
  ADMIN: 'ADMIN',
  TEACHER: 'TEACHER',
  STUDENT: 'STUDENT',
  PARENT: 'PARENT',
}

export const ALL_ROLES = Object.values(ROLES)

export const TEACHER_WRITABLE_ENDPOINTS = new Set([
  '/api/attendance',
  '/api/exams',
  '/api/homework',
  '/api/assignments',
  '/api/syllabus',
  '/api/routine',
  '/api/notices',
])

const ADMIN_ONLY_EXACT = new Set([
  '/',
  '/menu/hrm/staffs/departments',
  '/menu/hrm/staffs/designation',
  '/menu/fees-report',
  '/menu/people/students/student-promotion',
])

const ADMIN_ONLY_PREFIXES = [
  '/dashboard/charts/',
  '/menu/user-management/',
  '/menu/hrm/payroll/',
  '/menu/hrm/finance-accounts/',
  '/menu/hrm/leave/',
  '/menu/academic/finance-collection/',
  '/menu/membership-plan/',
  '/menu/cms/',
  '/menu/general-settings/',
  '/menu/layout/',
  '/menu/utilities/',
  '/menu/changelog/',
  '/menu/academic/library/',
  '/menu/academic/sports/',
  '/menu/academic/transport/',
  '/menu/academic/research/',
]

const ADMIN_TEACHER_EXACT = new Set([
  '/students',
  '/menu/people/students/student',
  '/teachers',
  '/menu/people/teachers/teacher',
  '/menu/people/teachers/all-teachers',
])

function matchesExactOrSubpath(path, base) {
  return path === base || path.startsWith(`${base}/`)
}

export function normalizeRole(role) {
  return typeof role === 'string' ? role.trim().toUpperCase() : ''
}

export function getDefaultRouteForRole(role) {
  const normalized = normalizeRole(role)
  if (normalized === ROLES.ADMIN) return '/'
  if (normalized === ROLES.TEACHER) return '/dashboards/teacher'
  if (normalized === ROLES.STUDENT) return '/dashboards/student'
  if (normalized === ROLES.PARENT) return '/dashboards/parent'
  return '/'
}

export function canMutateEndpoint(endpoint, role) {
  const normalized = normalizeRole(role)
  if (normalized === ROLES.ADMIN) return true
  if (normalized === ROLES.TEACHER) return TEACHER_WRITABLE_ENDPOINTS.has(endpoint)
  return false
}

export function getAllowedRolesForPath(path) {
  if (!path) return [ROLES.ADMIN]

  if (ADMIN_ONLY_EXACT.has(path) || ADMIN_ONLY_PREFIXES.some((prefix) => path.startsWith(prefix))) {
    return [ROLES.ADMIN]
  }
  if (matchesExactOrSubpath(path, '/dashboards/teacher')) {
    return [ROLES.ADMIN, ROLES.TEACHER]
  }
  if (matchesExactOrSubpath(path, '/dashboards/student')) {
    return [ROLES.ADMIN, ROLES.TEACHER, ROLES.STUDENT]
  }
  if (matchesExactOrSubpath(path, '/dashboards/parent')) {
    return [ROLES.ADMIN, ROLES.PARENT]
  }
  if (matchesExactOrSubpath(path, '/fees')) {
    return [ROLES.ADMIN, ROLES.STUDENT, ROLES.PARENT]
  }
  if (path === '/parents' || path.startsWith('/menu/people/parents/')) {
    return [ROLES.ADMIN]
  }
  if (ADMIN_TEACHER_EXACT.has(path)) {
    return [ROLES.ADMIN, ROLES.TEACHER]
  }
  return ALL_ROLES
}

export function canAccessPath(path, role) {
  const normalized = normalizeRole(role)
  if (!normalized) return false
  return getAllowedRolesForPath(path).includes(normalized)
}

function filterMenuItems(items, role) {
  return items
    .map((item) => {
      if (Array.isArray(item.children) && item.children.length > 0) {
        const filteredChildren = filterMenuItems(item.children, role)
        if (filteredChildren.length === 0) return null
        return { ...item, children: filteredChildren }
      }
      if (item.to) {
        return canAccessPath(item.to, role) ? item : null
      }
      return null
    })
    .filter(Boolean)
}

export function filterSidebarMenu(menu, role) {
  const normalized = normalizeRole(role)
  if (normalized === ROLES.ADMIN) {
    return menu
  }
  return menu
    .filter((group) => group.title !== 'Pages')
    .map((group) => {
      const filteredItems = filterMenuItems(group.items || [], normalized)
      if (filteredItems.length === 0) return null
      return { ...group, items: filteredItems }
    })
    .filter(Boolean)
}
