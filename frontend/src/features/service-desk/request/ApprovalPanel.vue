<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { useDecideApproval, type ServiceRequest } from './api'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const decide = useDecideApproval(() => props.request.key)
const approvers = computed(
  () => props.request.approval?.approvers.map((approver) => approver.displayName).join('、') ?? '',
)
const approvedBy = computed(
  () => props.request.approval?.approvedBy.map((approver) => approver.displayName).join('、') ?? '',
)
</script>

<template>
  <section
    v-if="request.approval"
    :aria-label="t('request.approval.waiting')"
    class="rounded-xl border border-amber-300 bg-amber-50 p-4 text-sm dark:border-amber-500/40 dark:bg-amber-500/10"
  >
    <p class="font-semibold text-amber-900 dark:text-amber-100">
      {{ t('request.approval.waiting') }}
    </p>
    <p class="mt-1 text-amber-900/80 dark:text-amber-100/80">
      {{ t('request.approval.approvers', { names: approvers }) }}
    </p>
    <p v-if="request.approval.needed > 1" class="mt-1 text-amber-900/80 dark:text-amber-100/80">
      {{
        t('request.approval.progress', {
          done: request.approval.approvedBy.length,
          needed: request.approval.needed,
        })
      }}
      <template v-if="request.approval.approvedBy.length > 0">
        {{ t('request.approval.approvedBy', { names: approvedBy }) }}
      </template>
    </p>
    <template v-if="request.approval.awaitsYou">
      <p class="mt-3">{{ t('request.approval.yourTurn') }}</p>
      <div class="mt-3 flex flex-wrap gap-2">
        <button
          type="button"
          :class="primaryButtonClass"
          :disabled="decide.isPending.value"
          @click="decide.mutate('APPROVED')"
        >
          {{ t('request.approval.approve') }}
        </button>
        <button
          type="button"
          :class="secondaryButtonClass"
          :disabled="decide.isPending.value"
          @click="decide.mutate('DECLINED')"
        >
          {{ t('request.approval.decline') }}
        </button>
      </div>
      <p v-if="decide.isError.value" role="alert" class="mt-2 text-red-600">
        {{ t('request.approval.failed') }}
      </p>
    </template>
  </section>
</template>
