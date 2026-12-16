<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { useDecideApproval, type ServiceRequest } from './api'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const decide = useDecideApproval(() => props.request.key)
const approvers = computed(() => {
  const approval = props.request.approval
  if (!approval) return ''
  return approval.approvers
    .map((approver) => {
      const delegation = approval.delegations.find((entry) => entry.approverId === approver.id)
      return delegation
        ? t('request.approval.delegated', {
            name: approver.displayName,
            delegate: delegation.delegate.displayName,
          })
        : approver.displayName
    })
    .join('、')
})
const approvedBy = computed(
  () => props.request.approval?.approvedBy.map((approver) => approver.displayName).join('、') ?? '',
)
</script>

<template>
  <section
    v-if="request.approval"
    :aria-label="t('request.approval.waiting')"
    class="rounded-xl border border-warning-line bg-warning-soft p-4 text-sm"
  >
    <p class="font-semibold text-warning-strong">
      {{ t('request.approval.waiting') }}
    </p>
    <p class="mt-1 text-warning-strong/80">
      {{ t('request.approval.approvers', { names: approvers }) }}
    </p>
    <p v-if="request.approval.needed > 1" class="mt-1 text-warning-strong/80">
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
    <p v-if="request.approval.stuck" class="mt-2 font-semibold text-danger">
      {{ t('request.approval.stuck') }}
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
      <p v-if="decide.isError.value" role="alert" class="mt-2 text-danger">
        {{ t('request.approval.failed') }}
      </p>
    </template>
  </section>
</template>
