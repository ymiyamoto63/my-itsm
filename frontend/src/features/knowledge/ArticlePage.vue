<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { formatDateTime } from '@/features/request'
import QueryState from '@/shared/ui/QueryState.vue'
import { useArticle } from './api'

const props = defineProps<{ projectKey: string; articleId: string }>()

const { t } = useI18n()
const article = useArticle(
  () => props.projectKey,
  () => props.articleId,
)
</script>

<template>
  <section class="mx-auto max-w-3xl px-6 py-8">
    <RouterLink
      :to="{ name: 'portal-project', params: { projectKey } }"
      class="text-sm text-slate-500 hover:text-slate-700 dark:text-slate-400"
    >
      ← {{ t('knowledge.backToProject') }}
    </RouterLink>
    <QueryState :queries="[article]">
      <article v-if="article.data.value" class="mt-3">
        <h1 class="text-2xl font-bold">{{ article.data.value.title }}</h1>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('knowledge.updatedAt', { time: formatDateTime(article.data.value.updatedAt) }) }}
        </p>
        <div class="mt-6 leading-relaxed whitespace-pre-wrap">{{ article.data.value.body }}</div>
      </article>
    </QueryState>
  </section>
</template>
