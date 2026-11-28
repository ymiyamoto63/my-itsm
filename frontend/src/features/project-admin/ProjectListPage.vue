<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { cardClass } from '@/shared/ui/classes'
import { useProjects, type Project } from '@/features/project'
import CreateProjectDialog from './CreateProjectDialog.vue'

const { t } = useI18n()
const router = useRouter()
const projects = useProjects()

async function openProject(project: Project) {
  await router.push({ name: 'admin-project', params: { projectKey: project.key } })
}
</script>

<template>
  <section class="mx-auto max-w-7xl px-6 py-10">
    <div class="flex flex-wrap items-end justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold">{{ t('projectAdmin.projects') }}</h1>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('projectAdmin.projectsLead') }}
        </p>
      </div>
      <CreateProjectDialog @created="openProject" />
    </div>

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
      {{ t('projectAdmin.noProjects') }}
    </p>
    <ul v-else class="mt-8 grid gap-4 sm:grid-cols-2">
      <li v-for="project in projects.data.value" :key="project.id">
        <RouterLink
          :to="{ name: 'admin-project', params: { projectKey: project.key } }"
          :class="[
            cardClass,
            'block p-5 transition hover:border-brand-500/60 hover:shadow-md focus-visible:outline-2 focus-visible:outline-brand-600',
          ]"
        >
          <span
            class="rounded-md bg-brand-50 px-1.5 py-0.5 font-mono text-xs font-semibold text-brand-700 dark:bg-brand-500/15 dark:text-brand-100"
          >
            {{ project.key }}
          </span>
          <p class="mt-2 font-semibold">{{ project.name }}</p>
          <p class="mt-1 line-clamp-2 text-sm text-slate-500 dark:text-slate-400">
            {{ project.description }}
          </p>
        </RouterLink>
      </li>
    </ul>
  </section>
</template>
