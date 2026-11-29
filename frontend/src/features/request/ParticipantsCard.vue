<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass, quietButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { useAddParticipant, useRemoveParticipant, type ServiceRequest } from './api'

const props = defineProps<{ request: ServiceRequest; canManage: boolean; viewerId: string }>()
const emit = defineEmits<{ left: [] }>()

const { t } = useI18n()
const add = useAddParticipant(() => props.request.key)
const removal = useRemoveParticipant(() => props.request.key)
const email = ref('')

function submit() {
  add.mutate(email.value.trim(), {
    onSuccess: () => {
      email.value = ''
    },
  })
}

function drop(userId: string) {
  removal.mutate(userId, {
    onSuccess: () => {
      if (userId === props.viewerId) {
        emit('left')
      }
    },
  })
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-label="t('request.participants.title')">
    <div>
      <h2 class="text-sm font-semibold">{{ t('request.participants.title') }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
        {{ t('request.participants.lead') }}
      </p>
    </div>
    <ul v-if="request.participants.length > 0" class="space-y-1">
      <li
        v-for="participant in request.participants"
        :key="participant.id"
        class="flex items-center justify-between gap-2 text-sm"
      >
        <span class="truncate">{{ participant.displayName }}</span>
        <button
          v-if="canManage"
          type="button"
          :class="quietButtonClass"
          :aria-label="t('request.participants.remove', { name: participant.displayName })"
          :disabled="removal.isPending.value"
          @click="drop(participant.id)"
        >
          ×
        </button>
        <button
          v-else-if="participant.id === viewerId"
          type="button"
          :class="quietButtonClass"
          :disabled="removal.isPending.value"
          @click="drop(participant.id)"
        >
          {{ t('request.participants.leave') }}
        </button>
      </li>
    </ul>
    <p v-else class="text-sm text-slate-500 dark:text-slate-400">
      {{ t('request.participants.none') }}
    </p>
    <form v-if="canManage" class="flex gap-2" @submit.prevent="submit">
      <input
        v-model="email"
        type="email"
        required
        :aria-label="t('request.participants.email')"
        :placeholder="t('request.participants.emailPlaceholder')"
        :class="inputClass"
      />
      <button
        type="submit"
        :class="secondaryButtonClass"
        :disabled="add.isPending.value || email.trim() === ''"
      >
        {{ t('request.participants.add') }}
      </button>
    </form>
    <p v-if="add.isError.value || removal.isError.value" role="alert" class="text-sm text-red-600">
      {{ t('request.participants.failed') }}
    </p>
  </section>
</template>
