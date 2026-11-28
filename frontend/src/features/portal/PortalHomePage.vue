<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCurrentUser } from '@/features/auth'
import { useProjects } from '@/features/project'
import { useMyRequests } from '@/features/request'
import { cardClass } from '@/shared/ui/classes'
import RequestList from './RequestList.vue'

const { t } = useI18n()
const { data: user } = useCurrentUser()
const projects = useProjects()
const requests = useMyRequests()
const recent = computed(() => requests.data.value?.slice(0, 5) ?? [])
</script>

<template>
  <section class="mx-auto max-w-5xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('portal.greeting', { name: user?.displayName }) }}</h1>
    <p class="mt-1 text-slate-500 dark:text-slate-400">{{ t('portal.lead') }}</p>

    <p v-if="projects.isPending.value" class="mt-8 text-sm text-slate-500">
      {{ t('common.loading') }}
    </p>
    <p v-else-if="projects.isError.value" role="alert" class="mt-8 text-sm text-red-600">
      {{ t('common.loadFailed') }}
    </p>
    <p
      v-else-if="projects.data.value?.length === 0"
      class="mt-8 rounded-2xl border border-dashed border-slate-300 p-10 text-center text-sm text-slate-500 dark:border-slate-700"
    >
      {{ t('portal.noProjects') }}
    </p>
    <ul v-else class="mt-6 grid gap-4 sm:grid-cols-2">
      <li v-for="project in projects.data.value" :key="project.id">
        <RouterLink
          :to="{ name: 'portal-project', params: { projectKey: project.key } }"
          :class="[
            cardClass,
            'block h-full p-5 transition hover:border-brand-500/60 hover:shadow-md focus-visible:outline-2 focus-visible:outline-brand-600',
          ]"
        >
          <p class="font-semibold">{{ project.name }}</p>
          <p class="mt-1 line-clamp-2 text-sm text-slate-500 dark:text-slate-400">
            {{ project.description }}
          </p>
        </RouterLink>
      </li>
    </ul>

    <div v-if="recent.length > 0" class="mt-12">
      <div class="flex items-baseline justify-between">
        <h2 class="text-lg font-semibold">{{ t('portal.recentRequests') }}</h2>
        <RouterLink :to="{ name: 'my-requests' }" class="text-sm text-brand-600 hover:underline">
          {{ t('portal.allRequests') }}
        </RouterLink>
      </div>
      <div :class="[cardClass, 'mt-3 overflow-hidden']">
        <RequestList :requests="recent" />
      </div>
    </div>
  </section>
</template>
