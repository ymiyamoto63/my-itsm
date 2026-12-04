<script setup lang="ts">
import { watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useProjects } from '@/features/platform/project'
import QueryState from '@/shared/ui/QueryState.vue'
import { placeholders } from './placeholders'
import ProjectTemplates from './ProjectTemplates.vue'

const props = defineProps<{ projectKey?: string }>()

const { t } = useI18n()
const router = useRouter()
const projects = useProjects()

watch(
  () => projects.data.value,
  async (all) => {
    const first = all?.[0]
    if ((props.projectKey ?? '') === '' && first !== undefined) {
      await router.replace({ name: 'reply-templates', params: { projectKey: first.key } })
    }
  },
  { immediate: true },
)
</script>

<template>
  <section class="mx-auto max-w-4xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('replyTemplate.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('replyTemplate.lead') }}</p>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
      {{ t('replyTemplate.placeholders', { list: placeholders.join('・') }) }}
    </p>

    <QueryState :queries="[projects]">
      <nav
        :aria-label="t('replyTemplate.projects')"
        class="mt-6 flex flex-wrap gap-1 border-b border-slate-200 dark:border-slate-800"
      >
        <RouterLink
          v-for="project in projects.data.value"
          :key="project.key"
          :to="{ name: 'reply-templates', params: { projectKey: project.key } }"
          :aria-current="project.key === props.projectKey ? 'page' : undefined"
          class="-mb-px border-b-2 px-3 py-2 text-sm font-medium transition"
          :class="
            project.key === props.projectKey
              ? 'border-brand-600 text-brand-700 dark:text-brand-100'
              : 'border-transparent text-slate-500 hover:text-slate-700 dark:text-slate-400'
          "
        >
          {{ project.name }}
        </RouterLink>
      </nav>

      <ProjectTemplates v-if="projectKey" :key="projectKey" :project-key="projectKey" />
    </QueryState>
  </section>
</template>
