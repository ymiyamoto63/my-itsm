import { computed, ref, toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { useCurrentUser } from '@/features/platform/auth'
import { useItServices } from '@/features/platform/it-service'
import { readStored, writeStored } from '@/shared/ui/stored'
import { useDepartments, type Department } from './api'

interface ChoosableService {
  key: string
  departmentId: string | null
}

export function preferredService(
  services: readonly ChoosableService[],
  remembered: string,
  myDepartmentIds: ReadonlySet<string>,
  countOf: (key: string) => number,
): string {
  if (services.some((service) => service.key === remembered)) return remembered
  const score = (service: ChoosableService) =>
    (service.departmentId !== null && myDepartmentIds.has(service.departmentId) ? 2 : 0) +
    (countOf(service.key) > 0 ? 1 : 0)
  return (
    services.reduce<ChoosableService | undefined>(
      (best, service) => (best === undefined || score(service) > score(best) ? service : best),
      undefined,
    )?.key ?? ''
  )
}

function myDepartmentIdsOf(departments: readonly Department[], userId: string | undefined) {
  return new Set(
    departments
      .filter((department) => department.members.some((member) => member.id === userId))
      .map((department) => department.id),
  )
}

export function useServiceChoice(
  page: string,
  countOf: MaybeRefOrGetter<(key: string) => number> = () => () => 0,
) {
  const storageKey = `serviceChoice.${page}`
  const remembered = ref(readStored(storageKey, z.string(), ''))
  const { data: user } = useCurrentUser()
  const itServices = useItServices()
  const departments = useDepartments()
  const itServiceKey = computed({
    get: () =>
      departments.data.value === undefined
        ? ''
        : preferredService(
            itServices.data.value ?? [],
            remembered.value,
            myDepartmentIdsOf(departments.data.value, user.value?.id),
            toValue(countOf),
          ),
    set: (key: string) => {
      remembered.value = key
      writeStored(storageKey, key)
    },
  })
  return { itServiceKey, itServices }
}
