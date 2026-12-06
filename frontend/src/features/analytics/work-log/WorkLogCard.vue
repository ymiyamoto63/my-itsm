<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, quietButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  useChangeWorkLog,
  useDeleteWorkLog,
  useLogWork,
  useRequestWorkLogs,
  type WorkLogBody,
} from './api'
import { formatDuration, localDate } from './work-time'
import WorkLogForm from './WorkLogForm.vue'

const props = defineProps<{ requestKey: string; itServiceKey: string }>()

const { t } = useI18n()
const logs = useRequestWorkLogs(() => props.requestKey)
const logWork = useLogWork(() => props.requestKey)
const change = useChangeWorkLog()
const deletion = useDeleteWorkLog()
const adding = ref(false)
const editing = ref<string | null>(null)
const today = localDate(new Date())
const dayFormat = new Intl.DateTimeFormat('ja-JP', { month: 'numeric', day: 'numeric' })

function dayLabel(date: string) {
  return dayFormat.format(new Date(`${date}T00:00:00`))
}

function startAdding() {
  logWork.reset()
  editing.value = null
  adding.value = true
}

function startEditing(id: string) {
  change.reset()
  adding.value = false
  editing.value = id
}

function add(body: WorkLogBody) {
  logWork.mutate(body, {
    onSuccess: () => {
      adding.value = false
    },
  })
}

function save(id: string, body: WorkLogBody) {
  change.mutate(
    { id, ...body },
    {
      onSuccess: () => {
        editing.value = null
      },
    },
  )
}
</script>

<template>
  <section :class="[cardClass, 'p-4']" :aria-labelledby="`work-logs-${requestKey}`">
    <div class="flex items-baseline justify-between gap-2">
      <h2 :id="`work-logs-${requestKey}`" class="text-sm font-semibold">
        {{ t('workLog.card.title') }}
      </h2>
      <RouterLink
        :to="{ name: 'work-report', params: { itServiceKey } }"
        class="text-xs text-brand-700 hover:underline dark:text-brand-100"
      >
        {{ t('workLog.card.report') }}
      </RouterLink>
    </div>
    <QueryState :queries="[logs]">
      <template v-if="logs.data.value">
        <p class="mt-2 text-lg font-semibold">
          {{ t('workLog.card.total', { duration: formatDuration(logs.data.value.totalMinutes) }) }}
        </p>
        <p
          v-if="logs.data.value.entries.length === 0 && !adding"
          class="mt-1 text-sm text-slate-500 dark:text-slate-400"
        >
          {{ t('workLog.card.empty') }}
        </p>
        <ul class="mt-2 divide-y divide-slate-200 text-sm dark:divide-slate-800">
          <li v-for="entry in logs.data.value.entries" :key="entry.id" class="py-2">
            <WorkLogForm
              v-if="editing === entry.id"
              :initial="entry"
              :today="today"
              :saving="change.isPending.value"
              :failed="change.isError.value"
              @save="(body) => save(entry.id, body)"
              @cancel="editing = null"
            />
            <div v-else class="flex items-start gap-2">
              <div class="min-w-0 flex-1">
                <p>
                  <span class="font-medium">{{ formatDuration(entry.minutes) }}</span>
                  <span class="text-slate-500 dark:text-slate-400">
                    · {{ dayLabel(entry.workedOn) }} · {{ entry.author.displayName }}</span
                  >
                </p>
                <p v-if="entry.note" class="break-words text-slate-600 dark:text-slate-300">
                  {{ entry.note }}
                </p>
              </div>
              <template v-if="entry.changeable">
                <button
                  type="button"
                  :class="quietButtonClass"
                  :aria-label="
                    t('workLog.editLabel', {
                      date: dayLabel(entry.workedOn),
                      duration: formatDuration(entry.minutes),
                    })
                  "
                  @click="startEditing(entry.id)"
                >
                  {{ t('workLog.edit') }}
                </button>
                <button
                  type="button"
                  :class="quietButtonClass"
                  :disabled="deletion.isPending.value"
                  :aria-label="
                    t('workLog.deleteLabel', {
                      date: dayLabel(entry.workedOn),
                      duration: formatDuration(entry.minutes),
                    })
                  "
                  @click="deletion.mutate(entry.id)"
                >
                  {{ t('workLog.delete') }}
                </button>
              </template>
            </div>
          </li>
        </ul>
        <p
          v-if="deletion.isError.value"
          role="alert"
          class="text-sm text-red-600 dark:text-red-400"
        >
          {{ t('common.deleteFailed') }}
        </p>
        <WorkLogForm
          v-if="adding"
          class="mt-2"
          :initial="null"
          :today="today"
          :saving="logWork.isPending.value"
          :failed="logWork.isError.value"
          @save="add"
          @cancel="adding = false"
        />
        <button v-else type="button" :class="[secondaryButtonClass, 'mt-2']" @click="startAdding">
          {{ t('workLog.card.add') }}
        </button>
      </template>
    </QueryState>
  </section>
</template>
