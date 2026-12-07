<script setup lang="ts">
import { useQueryClient } from '@tanstack/vue-query'
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { formatDateTime, isOpen, type ServiceRequest } from '@/features/service-desk/request'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import {
  REVIEW_LIMIT,
  useDeclareMajorIncident,
  useMajorIncident,
  useReviewMajorIncident,
  useWithdrawMajorIncident,
} from './api'
import { confirmAction } from '@/shared/ui/confirm'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const state = useMajorIncident(() => props.request.key)
const declare = useDeclareMajorIncident(() => props.request.key)
const withdraw = useWithdrawMajorIncident(() => props.request.key)
const review = useReviewMajorIncident(() => props.request.key)
const incident = computed(() => state.data.value?.incident ?? null)
const open = computed(() => isOpen(props.request.status.category))
const cause = ref('')
const actions = ref('')
const failed = computed(
  () => declare.isError.value || withdraw.isError.value || review.isError.value,
)
const canSave = computed(
  () => cause.value.trim() !== '' && actions.value.trim() !== '' && !review.isPending.value,
)

const queryClient = useQueryClient()
watch(open, () => queryClient.invalidateQueries({ queryKey: ['major-incidents'] }))

watch(
  () => incident.value?.review,
  (saved) => {
    cause.value = saved?.cause ?? ''
    actions.value = saved?.actions ?? ''
  },
  { immediate: true },
)

async function startDeclaring() {
  const confirmed = await confirmAction({
    message: t('majorIncident.card.declareConfirm'),
    action: t('majorIncident.card.declare'),
  })
  if (confirmed) declare.mutate(undefined)
}

async function startWithdrawing() {
  const confirmed = await confirmAction({
    message: t('majorIncident.card.withdrawConfirm'),
    action: t('majorIncident.card.withdraw'),
    destructive: true,
  })
  if (confirmed) withdraw.mutate(undefined)
}

function save() {
  if (!canSave.value) return
  review.mutate({ cause: cause.value.trim(), actions: actions.value.trim() })
}
</script>

<template>
  <section
    v-if="state.data.value && (incident !== null || open)"
    :class="[
      cardClass,
      'space-y-3 p-5',
      incident !== null && open ? 'border-red-300 dark:border-red-500/40' : '',
    ]"
    :aria-label="t('majorIncident.card.title')"
  >
    <div>
      <h2 class="text-sm font-semibold">{{ t('majorIncident.card.title') }}</h2>
      <p v-if="incident === null" class="mt-1 text-xs text-slate-500 dark:text-slate-400">
        {{ t('majorIncident.card.lead') }}
      </p>
      <p v-else class="mt-1 text-xs text-slate-500 dark:text-slate-400">
        {{
          t('majorIncident.declaredBy', {
            name: incident.declaredBy,
            at: formatDateTime(incident.declaredAt),
          })
        }}
      </p>
    </div>
    <button
      v-if="incident === null"
      type="button"
      :class="[secondaryButtonClass, 'text-red-700 dark:text-red-300']"
      :disabled="declare.isPending.value"
      @click="startDeclaring"
    >
      {{ t('majorIncident.card.declare') }}
    </button>
    <form v-else-if="!open" class="space-y-3" @submit.prevent="save">
      <p class="text-xs text-slate-500 dark:text-slate-400">
        {{ t('majorIncident.card.reviewLead') }}
      </p>
      <div class="space-y-1">
        <label for="major-incident-cause" class="block text-xs font-medium">
          {{ t('majorIncident.card.cause') }}
        </label>
        <textarea
          id="major-incident-cause"
          v-model="cause"
          rows="3"
          :maxlength="REVIEW_LIMIT"
          :class="inputClass"
        />
      </div>
      <div class="space-y-1">
        <label for="major-incident-actions" class="block text-xs font-medium">
          {{ t('majorIncident.card.actions') }}
        </label>
        <textarea
          id="major-incident-actions"
          v-model="actions"
          rows="3"
          :maxlength="REVIEW_LIMIT"
          :class="inputClass"
        />
      </div>
      <p v-if="incident.review" class="text-xs text-slate-500 dark:text-slate-400">
        {{
          t('majorIncident.card.saved', {
            name: incident.review.reviewedBy,
            at: formatDateTime(incident.review.reviewedAt),
          })
        }}
      </p>
      <button type="submit" :class="primaryButtonClass" :disabled="!canSave">
        {{ review.isPending.value ? t('majorIncident.card.saving') : t('majorIncident.card.save') }}
      </button>
    </form>
    <button
      v-if="incident !== null"
      type="button"
      :class="quietButtonClass"
      :disabled="withdraw.isPending.value"
      @click="startWithdrawing"
    >
      {{ t('majorIncident.card.withdraw') }}
    </button>
    <p v-if="failed" role="alert" class="text-sm text-red-600 dark:text-red-400">
      {{ t('majorIncident.card.failed') }}
    </p>
  </section>
</template>
