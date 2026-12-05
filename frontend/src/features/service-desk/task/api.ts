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

const tasksPath = (key: string) => `/api/requests/${encodeURIComponent(key)}/tasks`
const tasksKey = (key: string) => ['tasks', key]

export function useRequestTasks(key: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: tasksKey(toValue(key)),
    queryFn: () => getJson(tasksPath(toValue(key)), z.array(taskSchema)),
  }))
}

export function useTaskList(view: MaybeRefOrGetter<TaskView>) {
  return useQuery(() => ({
    queryKey: ['tasks', 'list', toValue(view)],
    queryFn: () => getJson(`/api/tasks?view=${toValue(view)}`, z.array(entrySchema)),
  }))
}

const templateSchema = z.object({ title: z.string(), teamId: z.uuid().nullable() })

export type TaskTemplate = z.infer<typeof templateSchema>

export const TEMPLATE_LIMIT = 20

const templatesPath = (supportDeskKey: string, typeId: string) =>
  `/api/support-desks/${encodeURIComponent(supportDeskKey)}/request-types/${typeId}/tasks`

export function useTaskTemplates(
  supportDeskKey: MaybeRefOrGetter<string>,
  typeId: MaybeRefOrGetter<string>,
) {
  return useQuery(() => ({
    queryKey: ['task-templates', toValue(supportDeskKey), toValue(typeId)],
    queryFn: () =>
      getJson(templatesPath(toValue(supportDeskKey), toValue(typeId)), z.array(templateSchema)),
  }))
}

export function useSaveTaskTemplates(
  supportDeskKey: MaybeRefOrGetter<string>,
  typeId: MaybeRefOrGetter<string>,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (tasks: TaskTemplate[]) =>
      sendJson(
        'PUT',
        templatesPath(toValue(supportDeskKey), toValue(typeId)),
        { tasks },
        z.array(templateSchema),
      ),
    onSuccess: (saved) => {
      queryClient.setQueryData(['task-templates', toValue(supportDeskKey), toValue(typeId)], saved)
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
    sendJson('POST', tasksPath(toValue(key)), input, taskSchema),
  )
}

export function useChangeTask(key: MaybeRefOrGetter<string>) {
  return useTaskMutation(({ id, ...body }: TaskChange) =>
    sendJson('PUT', `${tasksPath(toValue(key))}/${id}`, body, taskSchema),
  )
}

export function useRemoveTask(key: MaybeRefOrGetter<string>) {
  return useTaskMutation((id: string) => remove(`${tasksPath(toValue(key))}/${id}`))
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
