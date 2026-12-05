import type { RequestType } from '@/features/platform/support-desk'

export interface RequestTypeGroup {
  name: string
  types: RequestType[]
}

export function groupRequestTypes(types: RequestType[]): RequestTypeGroup[] {
  const groups = new Map<string, RequestType[]>()
  for (const type of types) {
    groups.set(type.group, [...(groups.get(type.group) ?? []), type])
  }
  const ungrouped = groups.get('')
  groups.delete('')
  return [
    ...[...groups].map(([name, members]) => ({ name, types: members })),
    ...(ungrouped === undefined ? [] : [{ name: '', types: ungrouped }]),
  ]
}

export function activeGroup(groups: RequestTypeGroup[], chosen: string | null): string | null {
  return groups.some((group) => group.name === chosen) ? chosen : null
}
