<script setup lang="ts">
import { ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass, secondaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useApprovalDelegation, useClearDelegation, useDelegateApprovals } from './api'

const { t } = useI18n()
const id = useId()
const delegation = useApprovalDelegation()
const save = useDelegateApprovals()
const clear = useClearDelegation()
const email = ref('')

function submit() {
  save.mutate(email.value.trim(), {
    onSuccess: () => {
      email.value = ''
    },
  })
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-labelledby="`${id}-title`">
    <div>
      <h2 :id="`${id}-title`" class="text-sm font-semibold">
        {{ t('approver.delegation.title') }}
      </h2>
      <p class="mt-1 text-xs text-muted">{{ t('approver.delegation.lead') }}</p>
    </div>
    <QueryState :queries="[delegation]">
      <div
        v-if="delegation.data.value?.delegate"
        class="flex flex-wrap items-center justify-between gap-2"
      >
        <p role="status" class="text-sm">
          {{
            t('approver.delegation.current', { name: delegation.data.value.delegate.displayName })
          }}
        </p>
        <button
          type="button"
          :class="secondaryButtonClass"
          :disabled="clear.isPending.value"
          @click="clear.mutate()"
        >
          {{ t('approver.delegation.clear') }}
        </button>
      </div>
      <form v-else class="flex gap-2" @submit.prevent="submit">
        <input
          v-model="email"
          type="email"
          required
          :aria-label="t('approver.delegation.email')"
          :placeholder="t('approver.emailPlaceholder')"
          :class="inputClass"
        />
        <button
          type="submit"
          :class="[secondaryButtonClass, 'shrink-0']"
          :disabled="save.isPending.value || email.trim() === ''"
        >
          {{ t('approver.delegation.save') }}
        </button>
      </form>
    </QueryState>
    <p v-if="save.isError.value || clear.isError.value" role="alert" class="text-sm text-danger">
      {{ t('approver.delegation.failed') }}
    </p>
  </section>
</template>
