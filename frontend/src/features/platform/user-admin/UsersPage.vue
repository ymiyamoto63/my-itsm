<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { inlineInputClass, inputClass } from '@/shared/ui/classes'
import { useDebounced } from '@/shared/ui/debounced'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { useAccounts, type Account, type AccountSearch } from './api'
import { searchLimit } from './account-draft'
import AccountEditor from './AccountEditor.vue'
import InviteForm from './InviteForm.vue'
import SignUpSetting from './SignUpSetting.vue'
import AppPage from '@/shared/ui/AppPage.vue'

const roles: Account['role'][] = ['CUSTOMER', 'AGENT', 'ADMIN']
const statusClasses: Record<Account['status'], string> = {
  INVITED: 'bg-amber-50 text-amber-800 dark:bg-amber-500/15 dark:text-amber-200',
  ACTIVE: 'bg-emerald-50 text-emerald-800 dark:bg-emerald-500/15 dark:text-emerald-200',
  DEACTIVATED: 'bg-slate-100 text-slate-600 dark:bg-slate-800 dark:text-slate-300',
}

const { t } = useI18n()
const typed = ref('')
const text = useDebounced(typed)
const role = ref<AccountSearch['role']>('')
const accounts = useAccounts(() => ({ text: text.value, role: role.value }))
const selectedId = ref<string>()
const selected = computed(() =>
  accounts.data.value?.find((account) => account.id === selectedId.value),
)
</script>

<template>
  <AppPage width="wide" :title="t('userAdmin.title')" :lead="t('userAdmin.lead')">
    <div class="mt-6 space-y-6">
      <div class="grid gap-6 lg:grid-cols-[1fr_22rem]">
        <InviteForm />
        <SignUpSetting />
      </div>

      <div class="flex flex-wrap gap-2">
        <input
          v-model="typed"
          type="search"
          :aria-label="t('userAdmin.search')"
          :placeholder="t('userAdmin.search')"
          :class="[inputClass, 'max-w-sm']"
        />
        <select
          v-model="role"
          :aria-label="t('userAdmin.roleFilter')"
          :class="[inlineInputClass, 'w-48']"
        >
          <option value="">{{ t('userAdmin.allRoles') }}</option>
          <option v-for="choice in roles" :key="choice" :value="choice">
            {{ t(`role.${choice}`) }}
          </option>
        </select>
      </div>

      <QueryState :queries="[accounts]">
        <div class="grid gap-6 lg:grid-cols-[1fr_22rem]">
          <div class="min-w-0">
            <EmptyState v-if="accounts.data.value?.length === 0" :message="t('userAdmin.none')" />
            <table v-else class="w-full text-left text-sm wrap-anywhere">
              <thead class="text-xs text-slate-500 dark:text-slate-400">
                <tr>
                  <th class="px-3 py-2 font-medium">{{ t('userAdmin.columns.name') }}</th>
                  <th class="px-3 py-2 font-medium">{{ t('userAdmin.columns.email') }}</th>
                  <th class="px-3 py-2 font-medium">{{ t('userAdmin.columns.role') }}</th>
                  <th class="px-3 py-2 font-medium">{{ t('userAdmin.columns.status') }}</th>
                </tr>
              </thead>
              <tbody>
                <tr
                  v-for="account in accounts.data.value"
                  :key="account.id"
                  class="cursor-pointer border-t border-slate-200 transition hover:bg-slate-50 dark:border-slate-800 dark:hover:bg-slate-800/50"
                  :class="{ 'bg-slate-100 dark:bg-slate-800': account.id === selectedId }"
                  @click="selectedId = account.id"
                >
                  <td class="px-3 py-2">
                    <button
                      type="button"
                      class="text-left font-medium hover:underline"
                      :aria-current="account.id === selectedId ? 'true' : undefined"
                      @click.stop="selectedId = account.id"
                    >
                      {{ account.displayName }}
                    </button>
                  </td>
                  <td class="px-3 py-2 text-slate-600 dark:text-slate-300">{{ account.email }}</td>
                  <td class="px-3 py-2">{{ t(`role.${account.role}`) }}</td>
                  <td class="px-3 py-2">
                    <span
                      class="rounded-full px-2 py-0.5 text-xs"
                      :class="statusClasses[account.status]"
                    >
                      {{ t(`userAdmin.status.${account.status}`) }}
                    </span>
                  </td>
                </tr>
              </tbody>
            </table>
            <p
              v-if="accounts.data.value?.length === searchLimit"
              class="mt-3 text-xs text-slate-500 dark:text-slate-400"
            >
              {{ t('userAdmin.limited', { count: searchLimit }) }}
            </p>
          </div>
          <AccountEditor v-if="selected" :account="selected" />
          <EmptyState v-else :message="t('userAdmin.pick')" />
        </div>
      </QueryState>
    </div>
  </AppPage>
</template>
