<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { PublishedArticles } from '@/features/knowledge'
import { useProject, useRequestTypes } from '@/features/project'
import { cardClass, emptyStateClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'

const props = defineProps<{ projectKey: string }>()

const { t } = useI18n()
const project = useProject(() => props.projectKey)
const requestTypes = useRequestTypes(() => props.projectKey)
</script>

<template>
  <section class="mx-auto max-w-3xl px-6 py-8">
    <RouterLink
      :to="{ name: 'home' }"
      class="text-sm text-slate-500 hover:text-slate-700 dark:text-slate-400"
    >
      ← {{ t('portal.helpCenter') }}
    </RouterLink>

    <QueryState :queries="[project, requestTypes]">
      <template v-if="project.data.value">
        <h1 class="mt-3 text-2xl font-bold">{{ project.data.value.name }}</h1>
        <p class="mt-1 text-slate-500 dark:text-slate-400">{{ project.data.value.description }}</p>

        <h2 class="mt-8 text-sm font-semibold text-slate-500 dark:text-slate-400">
          {{ t('portal.pickRequestType') }}
        </h2>
        <p v-if="requestTypes.data.value?.length === 0" :class="[emptyStateClass, 'mt-3']">
          {{ t('portal.noRequestTypes') }}
        </p>
        <ul v-else :class="[cardClass, 'mt-3 divide-y divide-slate-200 dark:divide-slate-800']">
          <li v-for="type in requestTypes.data.value" :key="type.id">
            <RouterLink
              :to="{ name: 'portal-new-request', params: { projectKey, requestTypeId: type.id } }"
              class="group flex items-center gap-4 px-5 py-4 transition first:rounded-t-2xl last:rounded-b-2xl hover:bg-slate-50 dark:hover:bg-slate-800/50"
            >
              <span class="min-w-0 flex-1">
                <span class="block font-medium">{{ type.name }}</span>
                <span class="block text-sm text-slate-500 dark:text-slate-400">
                  {{ type.description }}
                </span>
              </span>
              <span
                class="text-slate-400 transition group-hover:translate-x-0.5 group-hover:text-brand-600"
                aria-hidden="true"
                >→</span
              >
            </RouterLink>
          </li>
        </ul>

        <PublishedArticles :project-key="projectKey" class="mt-10" />
      </template>
    </QueryState>
  </section>
</template>
