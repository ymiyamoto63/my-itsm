<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCurrentUser } from '@/features/auth'
import {
  ActivityTimeline,
  formatDateTime,
  priorities,
  StatusBadge,
  useActivity,
  useChangeRequest,
  useComment,
  useRequest,
  useStaff,
  type Priority,
  type RequestStatus,
} from '@/features/request'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'

const props = defineProps<{ requestKey: string }>()

const { t } = useI18n()
const { data: me } = useCurrentUser()
const request = useRequest(() => props.requestKey)
const activity = useActivity(() => props.requestKey)
const staff = useStaff()
const change = useChangeRequest(() => props.requestKey)
const comment = useComment(() => props.requestKey)

const internal = ref(false)
const body = ref('')
const canSend = computed(() => body.value.trim() !== '' && !comment.isPending.value)

const changeError = computed(() => {
  const error = change.error.value
  if (error === null) return null
  return error instanceof HttpError && error.status === 409
    ? t('queue.conflict')
    : t('queue.changeFailed')
})

function moveTo(status: RequestStatus) {
  change.mutate({ kind: 'status', status })
}

function assign(assigneeId: string | null) {
  change.mutate({ kind: 'assignee', assigneeId })
}

function onAssigneeChange(event: Event) {
  const value = (event.target as HTMLSelectElement).value
  assign(value === '' ? null : value)
}

function onPriorityChange(event: Event) {
  change.mutate({
    kind: 'priority',
    priority: (event.target as HTMLSelectElement).value as Priority,
  })
}

function send() {
  if (!canSend.value) return
  comment.mutate(
    { body: body.value, internal: internal.value },
    {
      onSuccess: () => {
        body.value = ''
      },
    },
  )
}
</script>

<template>
  <section class="mx-auto max-w-7xl px-6 py-8">
    <RouterLink
      :to="{ name: 'queue' }"
      class="text-sm text-slate-500 hover:text-slate-700 dark:text-slate-400"
    >
      ← {{ t('queue.back') }}
    </RouterLink>

    <p v-if="request.isPending.value" class="mt-6 text-sm text-slate-500">
      {{ t('common.loading') }}
    </p>
    <p v-else-if="request.isError.value" role="alert" class="mt-6 text-sm text-red-600">
      {{
        request.error.value instanceof HttpError && request.error.value.status === 404
          ? t('queue.notFound')
          : t('common.loadFailed')
      }}
    </p>
    <div
      v-else-if="request.data.value"
      class="mt-4 grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_20rem]"
    >
      <div class="space-y-6">
        <article :class="[cardClass, 'p-6']">
          <p class="font-mono text-xs text-slate-500">{{ request.data.value.key }}</p>
          <h1 class="mt-1 text-xl font-bold break-words">{{ request.data.value.summary }}</h1>
          <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
            {{ request.data.value.reporter.displayName }} ·
            {{ request.data.value.requestTypeName }} ·
            {{ formatDateTime(request.data.value.createdAt) }}
          </p>

          <dl
            v-if="request.data.value.answers.length > 0"
            class="mt-5 grid gap-4 text-sm sm:grid-cols-2"
          >
            <div v-for="answer in request.data.value.answers" :key="answer.fieldId">
              <dt class="text-slate-500 dark:text-slate-400">{{ answer.label }}</dt>
              <dd class="mt-0.5 whitespace-pre-wrap">{{ answer.value }}</dd>
            </div>
          </dl>
          <div v-if="request.data.value.details" class="mt-5">
            <h2 class="text-sm text-slate-500 dark:text-slate-400">{{ t('queue.details') }}</h2>
            <p class="mt-1 text-sm whitespace-pre-wrap">{{ request.data.value.details }}</p>
          </div>
        </article>

        <section>
          <h2 class="mb-3 text-sm font-semibold">{{ t('request.activity.title') }}</h2>
          <ActivityTimeline v-if="activity.data.value" :activities="activity.data.value" />
        </section>

        <form
          :class="[
            cardClass,
            'overflow-hidden',
            internal ? 'border-amber-300 dark:border-amber-500/40' : '',
          ]"
          @submit.prevent="send"
        >
          <div
            role="radiogroup"
            :aria-label="t('queue.reply')"
            class="flex border-b border-slate-200 text-sm dark:border-slate-800"
          >
            <button
              type="button"
              role="radio"
              :aria-checked="!internal"
              :class="[
                'px-4 py-2 transition',
                !internal ? 'font-semibold text-brand-700 dark:text-brand-100' : 'text-slate-500',
              ]"
              @click="internal = false"
            >
              {{ t('queue.reply') }}
            </button>
            <button
              type="button"
              role="radio"
              :aria-checked="internal"
              :class="[
                'px-4 py-2 transition',
                internal ? 'font-semibold text-amber-700 dark:text-amber-200' : 'text-slate-500',
              ]"
              @click="internal = true"
            >
              {{ t('queue.internalNote') }}
            </button>
          </div>
          <textarea
            v-model="body"
            rows="4"
            :aria-label="internal ? t('queue.internalNote') : t('queue.reply')"
            :placeholder="internal ? t('queue.notePlaceholder') : t('queue.replyPlaceholder')"
            :class="[
              'block w-full resize-y border-0 px-4 py-3 text-sm outline-none',
              internal ? 'bg-amber-50 dark:bg-amber-500/10' : 'bg-transparent',
            ]"
            @keydown.meta.enter.prevent="send"
            @keydown.ctrl.enter.prevent="send"
          />
          <div
            class="flex items-center justify-end gap-3 border-t border-slate-200 px-4 py-2.5 dark:border-slate-800"
          >
            <p v-if="comment.isError.value" role="alert" class="text-sm text-red-600">
              {{ t('queue.commentFailed') }}
            </p>
            <button type="submit" :class="primaryButtonClass" :disabled="!canSend">
              {{
                comment.isPending.value
                  ? t('queue.sending')
                  : internal
                    ? t('queue.saveNote')
                    : t('queue.sendReply')
              }}
            </button>
          </div>
        </form>
      </div>

      <aside :class="[cardClass, 'space-y-6 p-5 lg:sticky lg:top-20']">
        <p v-if="changeError" role="alert" class="text-sm text-red-600">{{ changeError }}</p>

        <div>
          <h2 class="text-xs font-medium text-slate-500 dark:text-slate-400">
            {{ t('queue.status') }}
          </h2>
          <div class="mt-1.5"><StatusBadge :status="request.data.value.status" /></div>
          <p
            v-if="request.data.value.nextStatuses.length === 0"
            class="mt-3 text-xs text-slate-500"
          >
            {{ t('queue.noNextStatus') }}
          </p>
          <div v-else class="mt-3">
            <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('queue.moveTo') }}</p>
            <div class="mt-1.5 flex flex-wrap gap-2">
              <button
                v-for="next in request.data.value.nextStatuses"
                :key="next"
                type="button"
                :class="secondaryButtonClass"
                :disabled="change.isPending.value"
                @click="moveTo(next)"
              >
                {{ t(`request.status.${next}`) }}
              </button>
            </div>
          </div>
        </div>

        <div>
          <label for="assignee" class="text-xs font-medium text-slate-500 dark:text-slate-400">
            {{ t('queue.assignee') }}
          </label>
          <select
            id="assignee"
            :class="[inputClass, 'mt-1.5']"
            :value="request.data.value.assignee?.id ?? ''"
            :disabled="change.isPending.value"
            @change="onAssigneeChange"
          >
            <option value="">{{ t('queue.unassigned') }}</option>
            <option v-for="member in staff.data.value" :key="member.id" :value="member.id">
              {{ member.displayName }}
            </option>
          </select>
          <button
            v-if="me && request.data.value.assignee?.id !== me.id"
            type="button"
            class="mt-1.5 text-xs text-brand-600 hover:underline disabled:opacity-50"
            :disabled="change.isPending.value"
            @click="assign(me.id)"
          >
            {{ t('queue.assignToMe') }}
          </button>
        </div>

        <div>
          <label for="priority" class="text-xs font-medium text-slate-500 dark:text-slate-400">
            {{ t('queue.priority') }}
          </label>
          <select
            id="priority"
            :class="[inputClass, 'mt-1.5']"
            :value="request.data.value.priority"
            :disabled="change.isPending.value"
            @change="onPriorityChange"
          >
            <option v-for="priority in priorities" :key="priority" :value="priority">
              {{ t(`request.priority.${priority}`) }}
            </option>
          </select>
        </div>
      </aside>
    </div>
  </section>
</template>
