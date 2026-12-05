<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { cardClass, emptyStateClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { computed } from 'vue'
import { useCurrentUser } from '@/features/platform/auth'
import { useItServices, type ItService } from '@/features/platform/it-service'
import CreateItServiceDialog from './CreateItServiceDialog.vue'

const { t } = useI18n()
const router = useRouter()
const itServices = useItServices()
const currentUser = useCurrentUser()
const manageable = computed(() =>
  (itServices.data.value ?? []).filter((itService) => itService.manageable),
)

async function openItService(itService: ItService) {
  await router.push({ name: 'admin-it-service', params: { itServiceKey: itService.key } })
}
</script>

<template>
  <section class="mx-auto max-w-7xl px-6 py-10">
    <div class="flex flex-wrap items-end justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold">{{ t('itServiceAdmin.itServices') }}</h1>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('itServiceAdmin.itServicesLead') }}
        </p>
      </div>
      <CreateItServiceDialog
        v-if="currentUser.data.value?.role === 'ADMIN'"
        @created="openItService"
      />
    </div>

    <QueryState :queries="[itServices]">
      <p v-if="manageable.length === 0" :class="emptyStateClass">
        {{ t('itServiceAdmin.noItServices') }}
      </p>
      <ul v-else class="mt-8 grid gap-4 sm:grid-cols-2">
        <li v-for="itService in manageable" :key="itService.id">
          <RouterLink
            :to="{ name: 'admin-it-service', params: { itServiceKey: itService.key } }"
            :class="[
              cardClass,
              'block p-5 transition hover:border-brand-500/60 hover:shadow-md focus-visible:outline-2 focus-visible:outline-brand-600',
            ]"
          >
            <span
              class="rounded-md bg-brand-50 px-1.5 py-0.5 font-mono text-xs font-semibold text-brand-700 dark:bg-brand-500/15 dark:text-brand-100"
            >
              {{ itService.key }}
            </span>
            <p class="mt-2 font-semibold">{{ itService.name }}</p>
            <p class="mt-1 line-clamp-2 text-sm text-slate-500 dark:text-slate-400">
              {{ itService.description }}
            </p>
          </RouterLink>
        </li>
      </ul>
    </QueryState>
  </section>
</template>
