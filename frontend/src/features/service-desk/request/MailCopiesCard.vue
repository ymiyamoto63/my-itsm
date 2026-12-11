<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { inputClass, quietButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import SideCard from '@/shared/ui/SideCard.vue'
import { useAddMailCopy, useMailCopies, useRemoveMailCopy } from './api'

const props = defineProps<{ requestKey: string; canManage: boolean }>()

const { t } = useI18n()
const copies = useMailCopies(() => props.requestKey)
const add = useAddMailCopy(() => props.requestKey)
const removal = useRemoveMailCopy(() => props.requestKey)
const email = ref('')

function submit() {
  add.mutate(email.value.trim(), {
    onSuccess: () => {
      email.value = ''
    },
  })
}
</script>

<template>
  <SideCard
    v-if="copies.data.value && (canManage || copies.data.value.length > 0)"
    :title="t('request.mailCopies.title')"
    :lead="t('request.mailCopies.lead')"
    fold-id="mail-copies"
    :summary="t('common.count', { count: copies.data.value.length })"
  >
    <ul v-if="copies.data.value.length > 0" class="space-y-1">
      <li
        v-for="copy in copies.data.value"
        :key="copy"
        class="flex items-center justify-between gap-2 text-sm"
      >
        <span class="truncate">{{ copy }}</span>
        <button
          v-if="canManage"
          type="button"
          :class="quietButtonClass"
          :aria-label="t('request.mailCopies.remove', { email: copy })"
          :disabled="removal.isPending.value"
          @click="removal.mutate(copy)"
        >
          ×
        </button>
      </li>
    </ul>
    <p v-else class="text-sm text-muted">
      {{ t('request.mailCopies.none') }}
    </p>
    <form v-if="canManage" class="flex gap-2" @submit.prevent="submit">
      <input
        v-model="email"
        type="email"
        required
        :aria-label="t('request.mailCopies.email')"
        :placeholder="t('request.participants.emailPlaceholder')"
        :class="[inputClass, 'min-w-0 flex-1']"
      />
      <button
        type="submit"
        :class="[secondaryButtonClass, 'shrink-0 whitespace-nowrap']"
        :disabled="add.isPending.value || email.trim() === ''"
      >
        {{ t('request.mailCopies.add') }}
      </button>
    </form>
    <p v-if="add.isError.value || removal.isError.value" role="alert" class="text-sm text-danger">
      {{ t('request.mailCopies.failed') }}
    </p>
  </SideCard>
</template>
