<script setup lang="ts">
import { computed, ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { NOTE_LIMIT, type WorkLogBody } from './api'
import { formatDuration, parseDuration } from './work-time'

const props = defineProps<{
  initial: WorkLogBody | null
  today: string
  saving: boolean
  failed: boolean
}>()
const emit = defineEmits<{ save: [body: WorkLogBody]; cancel: [] }>()

const { t } = useI18n()
const id = useId()
const duration = ref(props.initial ? formatDuration(props.initial.minutes) : '')
const workedOn = ref(props.initial?.workedOn ?? props.today)
const note = ref(props.initial?.note ?? '')
const touched = ref(false)
const minutes = computed(() => parseDuration(duration.value))

function save() {
  touched.value = true
  if (minutes.value === null || workedOn.value === '') return
  emit('save', { minutes: minutes.value, workedOn: workedOn.value, note: note.value })
}
</script>

<template>
  <form class="space-y-3" @submit.prevent="save">
    <div class="grid grid-cols-2 gap-2">
      <div class="space-y-1">
        <label :for="`${id}-duration`" class="block text-xs font-medium">
          {{ t('workLog.form.duration') }}
        </label>
        <input
          :id="`${id}-duration`"
          v-model="duration"
          required
          :aria-describedby="`${id}-hint`"
          :aria-invalid="touched && minutes === null"
          :class="inputClass"
        />
      </div>
      <div class="space-y-1">
        <label :for="`${id}-date`" class="block text-xs font-medium">
          {{ t('workLog.form.workedOn') }}
        </label>
        <input :id="`${id}-date`" v-model="workedOn" type="date" required :class="inputClass" />
      </div>
    </div>
    <p
      :id="`${id}-hint`"
      class="text-xs"
      :class="touched && minutes === null ? 'text-red-600' : 'text-slate-500 dark:text-slate-400'"
    >
      {{
        touched && minutes === null
          ? t('workLog.form.invalidDuration')
          : minutes === null
            ? t('workLog.form.durationHint')
            : formatDuration(minutes)
      }}
    </p>
    <div class="space-y-1">
      <label :for="`${id}-note`" class="block text-xs font-medium">
        {{ t('workLog.form.note') }}
      </label>
      <input :id="`${id}-note`" v-model="note" :maxlength="NOTE_LIMIT" :class="inputClass" />
    </div>
    <p v-if="failed" role="alert" class="text-sm text-red-600">{{ t('workLog.form.failed') }}</p>
    <div class="flex justify-end gap-2">
      <button type="button" :class="secondaryButtonClass" @click="emit('cancel')">
        {{ t('workLog.form.cancel') }}
      </button>
      <button type="submit" :class="primaryButtonClass" :disabled="saving">
        {{ saving ? t('workLog.form.saving') : t('workLog.form.save') }}
      </button>
    </div>
  </form>
</template>
