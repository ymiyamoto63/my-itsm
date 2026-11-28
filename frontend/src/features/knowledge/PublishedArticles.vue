<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass } from '@/shared/ui/classes'
import { useArticles } from './api'

const props = defineProps<{ projectKey: string }>()

const { t } = useI18n()
const articles = useArticles(() => props.projectKey)
const published = computed(() => articles.data.value?.filter((article) => article.published) ?? [])
</script>

<template>
  <section v-if="published.length > 0" :aria-labelledby="`articles-${projectKey}`">
    <h2
      :id="`articles-${projectKey}`"
      class="text-sm font-semibold text-slate-500 dark:text-slate-400"
    >
      {{ t('knowledge.portalHeading') }}
    </h2>
    <ul :class="[cardClass, 'mt-3 divide-y divide-slate-200 dark:divide-slate-800']">
      <li v-for="article in published" :key="article.id">
        <RouterLink
          :to="{ name: 'portal-article', params: { projectKey, articleId: article.id } }"
          class="block px-5 py-3 transition first:rounded-t-2xl last:rounded-b-2xl hover:bg-slate-50 dark:hover:bg-slate-800/50"
        >
          <span class="block font-medium">{{ article.title }}</span>
          <span class="mt-0.5 line-clamp-1 text-sm text-slate-500 dark:text-slate-400">
            {{ article.body }}
          </span>
        </RouterLink>
      </li>
    </ul>
  </section>
</template>
