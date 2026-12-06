import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

export const taskStatuses = ['TODO', 'IN_PROGRESS', 'DONE'] as const
type TaskStatus = (typeof taskStatuses)[number]

export const TITLE_LIMIT = 200

const personSchema = z.object({ id: z.uuid(), displayName: z.string() })
const taskSchema = z.object({
  id: z.uuid(),
  title: z.string(),
  team: z.object({ id: z.uuid(), name: z.string() }).nullable(),
  assignee: personSchema.nullable(),
  status: z.enum(taskStatuses),
  createdBy: personSchema.nullable(),
  createdAt: z.iso.datetime({ offset: true }),
  completedAt: z.iso.datetime({ offset: true }).nullable(),
})

export type RequestTask = z.infer<typeof taskSchema>

export const taskViews = ['MINE', 'TEAMS', 'DONE'] as const
export type TaskView = (typeof taskViews)[number]

const entrySchema = z.object({
  task: taskSchema,
  requestKey: z.string(),
  requestSummary: z.string(),
})

export interface TaskInput {
  title: string
  teamId: string | null
  assigneeId: string | null
}

export interface TaskChange extends TaskInput {
  id: string
  status: TaskStatus
}

const tasksKey = (key: string) => ['tasks', key]

export function useRequestTasks(key: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: tasksKey(toValue(key)),
    queryFn: () =>
      getJson('/api/requests/{key}/tasks', z.array(taskSchema), { path: { key: toValue(key) } }),
  }))
}

export function useTaskList(view: MaybeRefOrGetter<TaskView>) {
  return useQuery(() => ({
    queryKey: ['tasks', 'list', toValue(view)],
    queryFn: () => getJson('/api/tasks', z.array(entrySchema), { query: { view: toValue(view) } }),
  }))
}

const templateSchema = z.object({ title: z.string(), teamId: z.uuid().nullable() })

export type TaskTemplate = z.infer<typeof templateSchema>

export const TEMPLATE_LIMIT = 20

export function useTaskTemplates(
  itServiceKey: MaybeRefOrGetter<string>,
  typeId: MaybeRefOrGetter<string>,
) {
  return useQuery(() => ({
    queryKey: ['task-templates', toValue(itServiceKey), toValue(typeId)],
    queryFn: () =>
      getJson('/api/services/{key}/request-types/{typeId}/tasks', z.array(templateSchema), {
        path: { key: toValue(itServiceKey), typeId: toValue(typeId) },
      }),
  }))
}

export function useSaveTaskTemplates(
  itServiceKey: MaybeRefOrGetter<string>,
  typeId: MaybeRefOrGetter<string>,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (tasks: TaskTemplate[]) =>
      sendJson(
        'PUT',
        '/api/services/{key}/request-types/{typeId}/tasks',
        { tasks },
        z.array(templateSchema),
        { path: { key: toValue(itServiceKey), typeId: toValue(typeId) } },
      ),
    onSuccess: (saved) => {
      queryClient.setQueryData(['task-templates', toValue(itServiceKey), toValue(typeId)], saved)
    },
  })
}

function useTaskMutation<T>(mutationFn: (input: T) => Promise<unknown>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['tasks'] }),
  })
}

export function useAddTask(key: MaybeRefOrGetter<string>) {
  return useTaskMutation((input: TaskInput) =>
    sendJson('POST', '/api/requests/{key}/tasks', input, taskSchema, {
      path: { key: toValue(key) },
    }),
  )
}

export function useChangeTask(key: MaybeRefOrGetter<string>) {
  return useTaskMutation(({ id, ...body }: TaskChange) =>
    sendJson('PUT', '/api/requests/{key}/tasks/{id}', body, taskSchema, {
      path: { key: toValue(key), id },
    }),
  )
}

export function useRemoveTask(key: MaybeRefOrGetter<string>) {
  return useTaskMutation((id: string) =>
    remove('/api/requests/{key}/tasks/{id}', { path: { key: toValue(key), id } }),
  )
}

export function changeOf(task: RequestTask): TaskChange {
  return {
    id: task.id,
    title: task.title,
    teamId: task.team?.id ?? null,
    assigneeId: task.assignee?.id ?? null,
    status: task.status,
  }
}
