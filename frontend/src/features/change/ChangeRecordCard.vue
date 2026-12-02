<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import { ROLLBACK_PLAN_LIMIT, useChangeRecord, useSaveChangeRecord, type ChangeType } from './api'

const props = defineProps<{ changeKey: string }>()

const { t } = useI18n()
const record = useChangeRecord(() => props.changeKey)
const save = useSaveChangeRecord(() => props.changeKey)
const type = ref<ChangeType>('NORMAL')
const rollbackPlan = ref('')
const choosableTypes: ChangeType[] = ['NORMAL', 'EMERGENCY']

watch(
  () => record.data.value,
  (saved) => {
    type.value = saved?.type ?? 'NORMAL'
    rollbackPlan.value = saved?.rollbackPlan ?? ''
  },
  { immediate: true },
)

const standard = computed(() => record.data.value?.type === 'STANDARD')

function submit() {
  if (save.isPending.value) return
  save.mutate({ type: type.value, rollbackPlan: rollbackPlan.value.trim() })
}
</script>

<template>
  <section
    v-if="record.data.value"
    :class="[cardClass, 'space-y-3 p-5']"
    :aria-label="t('change.record.title')"
  >
    <div>
      <h2 class="text-sm font-semibold">{{ t('change.record.title') }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">{{ t('change.record.lead') }}</p>
    </div>
    <form class="space-y-3" @submit.prevent="submit">
      <div class="space-y-1">
        <label for="change-type" class="block text-xs font-medium">
          {{ t('change.record.type') }}
        </label>
        <p v-if="standard" id="change-type" class="text-sm">
          {{ t('change.record.types.STANDARD') }}
          <span class="block text-xs text-slate-500 dark:text-slate-400">
            {{ t('change.record.standardNote') }}
          </span>
        </p>
        <select v-else id="change-type" v-model="type" :class="inputClass">
          <option v-for="choice in choosableTypes" :key="choice" :value="choice">
            {{ t(`change.record.types.${choice}`) }}
          </option>
        </select>
      </div>
      <div class="space-y-1">
        <label for="change-rollback-plan" class="block text-xs font-medium">
          {{ t('change.record.rollbackPlan') }}
        </label>
        <textarea
          id="change-rollback-plan"
          v-model="rollbackPlan"
          rows="3"
          :maxlength="ROLLBACK_PLAN_LIMIT"
          :class="inputClass"
        />
      </div>
      <button type="submit" :class="primaryButtonClass" :disabled="save.isPending.value">
        {{ save.isPending.value ? t('change.record.saving') : t('change.record.save') }}
      </button>
      <p v-if="save.isSuccess.value" role="status" class="text-xs text-slate-500">
        {{ t('change.record.saved') }}
      </p>
      <p v-if="save.isError.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
        {{ t('change.record.failed') }}
      </p>
    </form>
  </section>
</template>
