<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { cardClass, emptyStateClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useSupportDesks, type SupportDesk } from '@/features/platform/support-desk'
import CreateSupportDeskDialog from './CreateSupportDeskDialog.vue'

const { t } = useI18n()
const router = useRouter()
const supportDesks = useSupportDesks()

async function openSupportDesk(supportDesk: SupportDesk) {
  await router.push({ name: 'admin-support-desk', params: { supportDeskKey: supportDesk.key } })
}
</script>

<template>
  <section class="mx-auto max-w-7xl px-6 py-10">
    <div class="flex flex-wrap items-end justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold">{{ t('supportDeskAdmin.supportDesks') }}</h1>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('supportDeskAdmin.supportDesksLead') }}
        </p>
      </div>
      <CreateSupportDeskDialog @created="openSupportDesk" />
    </div>

    <QueryState :queries="[supportDesks]">
      <p v-if="supportDesks.data.value?.length === 0" :class="emptyStateClass">
        {{ t('supportDeskAdmin.noSupportDesks') }}
      </p>
      <ul v-else class="mt-8 grid gap-4 sm:grid-cols-2">
        <li v-for="supportDesk in supportDesks.data.value" :key="supportDesk.id">
          <RouterLink
            :to="{ name: 'admin-support-desk', params: { supportDeskKey: supportDesk.key } }"
            :class="[
              cardClass,
              'block p-5 transition hover:border-brand-500/60 hover:shadow-md focus-visible:outline-2 focus-visible:outline-brand-600',
            ]"
          >
            <span
              class="rounded-md bg-brand-50 px-1.5 py-0.5 font-mono text-xs font-semibold text-brand-700 dark:bg-brand-500/15 dark:text-brand-100"
            >
              {{ supportDesk.key }}
            </span>
            <p class="mt-2 font-semibold">{{ supportDesk.name }}</p>
            <p class="mt-1 line-clamp-2 text-sm text-slate-500 dark:text-slate-400">
              {{ supportDesk.description }}
            </p>
          </RouterLink>
        </li>
      </ul>
    </QueryState>
  </section>
</template>
