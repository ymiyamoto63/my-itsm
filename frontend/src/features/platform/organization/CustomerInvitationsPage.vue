<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import AppPage from '@/shared/ui/AppPage.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import { useInvitableOrganizations, useInviteCustomer } from './api'

const { t } = useI18n()
const organizations = useInvitableOrganizations()
const invite = useInviteCustomer()
const organizationId = ref('')
const email = ref('')
const displayName = ref('')
const result = ref('')

const choices = computed(() =>
  (organizations.data.value ?? []).map((organization) => ({
    id: organization.id,
    name: organization.name,
    label:
      organization.companyName === null
        ? organization.name
        : t('organization.invite.inCompany', {
            organization: organization.name,
            company: organization.companyName,
          }),
  })),
)

const error = computed(() => {
  const failure = invite.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('organization.failed')
})

const canSubmit = computed(
  () =>
    organizationId.value !== '' &&
    email.value.trim() !== '' &&
    displayName.value.trim() !== '' &&
    !invite.isPending.value,
)

function submit() {
  if (!canSubmit.value) return
  const organization = choices.value.find((choice) => choice.id === organizationId.value)
  const address = email.value.trim()
  invite.mutate(
    { organizationId: organizationId.value, email: address, displayName: displayName.value.trim() },
    {
      onSuccess: (outcome) => {
        result.value = t(
          outcome.invited ? 'organization.invite.invited' : 'organization.invite.added',
          {
            email: address,
            organization: organization?.name ?? '',
          },
        )
        email.value = ''
        displayName.value = ''
      },
    },
  )
}
</script>

<template>
  <AppPage :title="t('organization.invite.title')" :lead="t('organization.invite.lead')">
    <QueryState :queries="[organizations]">
      <EmptyState v-if="choices.length === 0" :message="t('organization.invite.none')" />
      <form v-else :class="[cardClass, 'grid gap-3 p-4 sm:grid-cols-3']" @submit.prevent="submit">
        <label class="space-y-1 text-xs font-medium">
          <span class="block">{{ t('organization.invite.organization') }}</span>
          <select v-model="organizationId" :class="inputClass">
            <option value="" disabled>{{ t('organization.invite.pickOrganization') }}</option>
            <option v-for="choice in choices" :key="choice.id" :value="choice.id">
              {{ choice.label }}
            </option>
          </select>
        </label>
        <label class="space-y-1 text-xs font-medium">
          <span class="block">{{ t('organization.invite.email') }}</span>
          <input v-model="email" type="email" autocomplete="off" :class="inputClass" />
        </label>
        <label class="space-y-1 text-xs font-medium">
          <span class="block">{{ t('organization.invite.displayName') }}</span>
          <input v-model="displayName" autocomplete="off" :class="inputClass" />
        </label>
        <div class="sm:col-span-3">
          <button type="submit" :class="primaryButtonClass" :disabled="!canSubmit">
            {{ t('organization.invite.submit') }}
          </button>
        </div>
      </form>
    </QueryState>
    <p v-if="error" role="alert" class="mt-3 text-sm text-danger">{{ error }}</p>
    <p v-else-if="result" role="status" class="mt-3 text-sm">{{ result }}</p>
  </AppPage>
</template>
