<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCurrentUser } from '@/features/platform/auth'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import {
  useResendInvitation,
  useUpdateAccount,
  type Account,
  type AccountChange,
  type Invitation,
} from './api'
import { changeToSave, draftOf } from './account-draft'
import InvitationLink from './InvitationLink.vue'

const props = defineProps<{ account: Account }>()

const roles: Account['role'][] = ['CUSTOMER', 'AGENT', 'ADMIN']

const { t } = useI18n()
const { data: currentUser } = useCurrentUser()
const update = useUpdateAccount()
const resend = useResendInvitation()
const draft = ref<AccountChange>(draftOf(props.account))
const saved = ref(false)
const resent = ref<Invitation>()

watch(
  () => props.account,
  (account) => {
    draft.value = draftOf(account)
  },
)
watch(
  () => props.account.id,
  () => {
    saved.value = false
    resent.value = undefined
    update.reset()
    resend.reset()
  },
)

const isSelf = computed(() => currentUser.value?.id === props.account.id)
const change = computed(() => changeToSave(props.account, draft.value))
const error = computed(() => {
  const failure = update.error.value ?? resend.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('userAdmin.failed')
})

function save() {
  if (change.value === null) return
  saved.value = false
  update.mutate(change.value, {
    onSuccess: () => {
      saved.value = true
    },
  })
}

function resendInvitation() {
  resend.mutate(props.account.id, {
    onSuccess: (invitation) => {
      resent.value = invitation
    },
  })
}
</script>

<template>
  <section :class="[cardClass, 'space-y-5 p-5']" :aria-label="account.displayName">
    <div>
      <h2 class="text-base font-semibold">{{ account.displayName }}</h2>
      <p class="text-sm text-slate-500 dark:text-slate-400">{{ account.email }}</p>
    </div>
    <form class="space-y-4" @submit.prevent="save">
      <div class="space-y-1.5">
        <label for="account-name" class="block text-sm font-medium">
          {{ t('userAdmin.edit.displayName') }}
        </label>
        <input id="account-name" v-model="draft.displayName" :class="inputClass" />
      </div>
      <div class="space-y-1.5">
        <label for="account-role" class="block text-sm font-medium">
          {{ t('userAdmin.edit.role') }}
        </label>
        <select
          id="account-role"
          v-model="draft.role"
          :class="inputClass"
          :disabled="isSelf || account.role === 'ADMIN'"
        >
          <option
            v-for="choice in roles"
            :key="choice"
            :value="choice"
            :disabled="choice === 'ADMIN' && account.role !== 'ADMIN'"
          >
            {{ t(`role.${choice}`) }}
          </option>
        </select>
        <p class="text-xs text-slate-500 dark:text-slate-400">
          {{ t('userAdmin.adminsHint') }}
        </p>
      </div>
      <div class="space-y-1">
        <label class="flex items-center gap-2 text-sm font-medium">
          <input
            v-model="draft.active"
            type="checkbox"
            :disabled="isSelf || account.role === 'ADMIN'"
          />
          {{ t('userAdmin.edit.active') }}
        </label>
        <p class="text-xs text-slate-500 dark:text-slate-400">
          {{ isSelf ? t('userAdmin.edit.self') : t('userAdmin.edit.activeHint') }}
        </p>
      </div>
      <div class="flex items-center gap-3">
        <button
          type="submit"
          :class="primaryButtonClass"
          :disabled="change === null || update.isPending.value"
        >
          {{ t('userAdmin.edit.save') }}
        </button>
        <p v-if="saved" role="status" class="text-sm text-slate-600 dark:text-slate-300">
          {{ t('userAdmin.edit.saved') }}
        </p>
      </div>
    </form>
    <p v-if="error" role="alert" class="text-sm text-red-600 dark:text-red-400">{{ error }}</p>
    <div
      v-if="account.status === 'INVITED'"
      class="space-y-3 border-t border-slate-200 pt-4 dark:border-slate-800"
    >
      <p class="text-sm text-slate-600 dark:text-slate-300">{{ t('userAdmin.edit.resendHint') }}</p>
      <button
        type="button"
        :class="secondaryButtonClass"
        :disabled="resend.isPending.value"
        @click="resendInvitation"
      >
        {{ t('userAdmin.edit.resend') }}
      </button>
      <InvitationLink v-if="resent" :invitation="resent" />
    </div>
  </section>
</template>
