import type { RequestType } from '@/features/project'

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
