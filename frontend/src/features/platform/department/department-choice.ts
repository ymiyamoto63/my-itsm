import { computed, ref } from 'vue'
import { z } from 'zod'
import { useCurrentUser } from '@/features/platform/auth'
import { readStored, writeStored } from '@/shared/ui/stored'
import { useDepartments, type Department, type DepartmentRole } from './api'

const roleWeight: Record<DepartmentRole, number> = { LEAD: 3, REGULAR: 2, CONTRACT: 1 }

export function preferredDepartment(
  departments: readonly Department[],
  remembered: string,
  userId: string | undefined,
): string {
  if (departments.some((department) => department.id === remembered)) return remembered
  const score = (department: Department) => {
    const membership = department.members.find((member) => member.id === userId)
    if (membership === undefined) return 0
    return roleWeight[membership.role] * 2 + (department.administersSystem ? 0 : 1)
  }
  return (
    departments.reduce<Department | undefined>(
      (best, department) =>
        best === undefined || score(department) > score(best) ? department : best,
      undefined,
    )?.id ?? ''
  )
}

export function useDepartmentChoice(page: string) {
  const storageKey = `departmentChoice.${page}`
  const remembered = ref(readStored(storageKey, z.string(), ''))
  const { data: user } = useCurrentUser()
  const departments = useDepartments()
  const departmentId = computed({
    get: () => preferredDepartment(departments.data.value ?? [], remembered.value, user.value?.id),
    set: (id: string) => {
      remembered.value = id
      writeStored(storageKey, id)
    },
  })
  return { departmentId, departments }
}
