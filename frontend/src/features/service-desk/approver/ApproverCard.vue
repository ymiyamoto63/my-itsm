<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import type { ServiceRequest } from '@/features/service-desk/request'
import { cardClass, inputClass, quietButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { useAddApprover, useRemoveApprover } from './api'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const add = useAddApprover(() => props.request.key)
const removal = useRemoveApprover(() => props.request.key)
const email = ref('')
const approved = computed(
  () => new Set(props.request.approval?.approvedBy.map((approver) => approver.id) ?? []),
)

function submit() {
  add.mutate(email.value.trim(), {
    onSuccess: () => {
      email.value = ''
    },
  })
}
</script>

<template>
  <section
    v-if="request.approval"
    :class="[cardClass, 'space-y-3 p-5']"
    :aria-label="t('approver.title')"
  >
    <div>
      <h2 class="text-sm font-semibold">{{ t('approver.title') }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">{{ t('approver.lead') }}</p>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
        {{ t('approver.needed', { needed: request.approval.needed }) }}
      </p>
    </div>
    <ul class="space-y-1">
      <li
        v-for="approver in request.approval.approvers"
        :key="approver.id"
        class="flex items-center justify-between gap-2 text-sm"
      >
        <span class="truncate">{{ approver.displayName }}</span>
        <span
          v-if="approved.has(approver.id)"
          class="text-xs text-emerald-700 dark:text-emerald-300"
        >
          {{ t('approver.approved') }}
        </span>
        <button
          v-else
          type="button"
          :class="quietButtonClass"
          :aria-label="t('approver.remove', { name: approver.displayName })"
          :disabled="removal.isPending.value"
          @click="removal.mutate(approver.id)"
        >
          ×
        </button>
      </li>
    </ul>
    <form class="flex gap-2" @submit.prevent="submit">
      <input
        v-model="email"
        type="email"
        required
        :aria-label="t('approver.email')"
        :placeholder="t('approver.emailPlaceholder')"
        :class="inputClass"
      />
      <button
        type="submit"
        :class="secondaryButtonClass"
        :disabled="add.isPending.value || email.trim() === ''"
      >
        {{ t('approver.add') }}
      </button>
    </form>
    <p v-if="add.isError.value || removal.isError.value" role="alert" class="text-sm text-red-600">
      {{ t('approver.failed') }}
    </p>
  </section>
</template>
