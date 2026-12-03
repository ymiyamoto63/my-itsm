<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { inputClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useAddMember, useMembers, useRemoveMember } from './api'

const props = defineProps<{ serviceAccountId: string }>()

const { t } = useI18n()
const members = useMembers(() => props.serviceAccountId)
const addMember = useAddMember(() => props.serviceAccountId)
const removeMember = useRemoveMember(() => props.serviceAccountId)
const email = ref('')

const error = computed(() => {
  const failure = addMember.error.value ?? removeMember.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('serviceAccount.failed')
})

function add() {
  addMember.mutate(email.value.trim(), {
    onSuccess: () => {
      email.value = ''
    },
  })
}
</script>

<template>
  <section class="space-y-4">
    <h2 class="font-semibold">{{ t('serviceAccount.members') }}</h2>
    <form class="flex flex-wrap gap-2" @submit.prevent="add">
      <input
        v-model="email"
        type="email"
        autocomplete="off"
        :aria-label="t('serviceAccount.memberEmail')"
        :placeholder="t('serviceAccount.memberEmail')"
        :class="[inputClass, 'max-w-sm']"
      />
      <button
        type="submit"
        :class="primaryButtonClass"
        :disabled="email.trim() === '' || addMember.isPending.value"
      >
        {{ t('serviceAccount.addMember') }}
      </button>
    </form>
    <p v-if="error" role="alert" class="text-sm text-red-600 dark:text-red-400">{{ error }}</p>
    <QueryState :queries="[members]">
      <p v-if="members.data.value?.length === 0" class="text-sm text-slate-500 dark:text-slate-400">
        {{ t('serviceAccount.noMembers') }}
      </p>
      <ul v-else class="divide-y divide-slate-200 text-sm dark:divide-slate-800">
        <li
          v-for="member in members.data.value"
          :key="member.id"
          class="flex items-center justify-between gap-4 py-2"
        >
          <span>
            <span class="font-medium">{{ member.displayName }}</span>
            <span class="ml-2 text-slate-500 dark:text-slate-400">{{ member.email }}</span>
          </span>
          <button
            type="button"
            :class="quietButtonClass"
            :disabled="removeMember.isPending.value"
            :aria-label="t('serviceAccount.removeMember', { name: member.displayName })"
            @click="removeMember.mutate(member.id)"
          >
            {{ t('common.delete') }}
          </button>
        </li>
      </ul>
    </QueryState>
  </section>
</template>
