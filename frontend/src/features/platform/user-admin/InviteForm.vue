<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import { useInvite, type Invitation, type NewAccount } from './api'
import InvitationLink from './InvitationLink.vue'

const roles: NewAccount['role'][] = ['CUSTOMER', 'AGENT', 'ADMIN']

const { t } = useI18n()
const invite = useInvite()
const email = ref('')
const displayName = ref('')
const role = ref<NewAccount['role']>('CUSTOMER')
const sent = ref<Invitation>()

const error = computed(() => {
  const failure = invite.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('userAdmin.failed')
})

function submit() {
  invite.mutate(
    { email: email.value.trim(), displayName: displayName.value.trim(), role: role.value },
    {
      onSuccess: (invitation) => {
        sent.value = invitation
        email.value = ''
        displayName.value = ''
      },
    },
  )
}
</script>

<template>
  <section :class="[cardClass, 'p-5']" aria-labelledby="invite-title">
    <h2 id="invite-title" class="text-base font-semibold">{{ t('userAdmin.invite.title') }}</h2>
    <form
      class="mt-4 grid gap-3 sm:grid-cols-[1fr_1fr_10rem_auto] sm:items-end"
      @submit.prevent="submit"
    >
      <div class="space-y-1.5">
        <label for="invite-email" class="block text-sm font-medium">
          {{ t('userAdmin.invite.email') }}
        </label>
        <input id="invite-email" v-model="email" type="email" :class="inputClass" />
      </div>
      <div class="space-y-1.5">
        <label for="invite-name" class="block text-sm font-medium">
          {{ t('userAdmin.invite.displayName') }}
        </label>
        <input id="invite-name" v-model="displayName" :class="inputClass" />
      </div>
      <div class="space-y-1.5">
        <label for="invite-role" class="block text-sm font-medium">
          {{ t('userAdmin.invite.role') }}
        </label>
        <select
          id="invite-role"
          v-model="role"
          aria-describedby="invite-role-hint"
          :class="inputClass"
        >
          <option
            v-for="choice in roles"
            :key="choice"
            :value="choice"
            :disabled="choice === 'ADMIN'"
          >
            {{ t(`role.${choice}`) }}
          </option>
        </select>
      </div>
      <button
        type="submit"
        :class="primaryButtonClass"
        :disabled="email.trim() === '' || displayName.trim() === '' || invite.isPending.value"
      >
        {{ t('userAdmin.invite.submit') }}
      </button>
      <p id="invite-role-hint" class="text-xs text-muted sm:col-span-full">
        {{ t('userAdmin.adminsHint') }}
      </p>
    </form>
    <p v-if="error" role="alert" class="mt-3 text-sm text-danger">
      {{ error }}
    </p>
    <InvitationLink v-if="sent" :invitation="sent" class="mt-4" />
  </section>
</template>
