<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass } from '@/shared/ui/classes'
import { useArticles } from './api'
import { useDebounced } from '@/shared/ui/debounced'

const props = defineProps<{ projectKey: string }>()

const { t } = useI18n()
const typed = ref('')
const query = useDebounced(typed)
const articles = useArticles(() => props.projectKey, query)
const everything = useArticles(() => props.projectKey)
const published = computed(() => articles.data.value?.filter((article) => article.published) ?? [])
const hasArticles = computed(
  () => everything.data.value?.some((article) => article.published) ?? false,
)
</script>

<template>
  <section v-if="hasArticles" :aria-labelledby="`articles-${projectKey}`">
    <div class="flex flex-wrap items-center justify-between gap-3">
      <h2
        :id="`articles-${projectKey}`"
        class="text-sm font-semibold text-slate-500 dark:text-slate-400"
      >
        {{ t('knowledge.portalHeading') }}
      </h2>
      <input
        v-model="typed"
        type="search"
        :aria-label="t('knowledge.search')"
        :placeholder="t('knowledge.searchPlaceholder')"
        :class="[inputClass, 'w-full sm:w-72']"
      />
    </div>
    <p
      v-if="published.length === 0"
      class="mt-3 rounded-2xl border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500 dark:border-slate-700"
    >
      {{ t('knowledge.noMatch', { query }) }}
    </p>
    <ul v-else :class="[cardClass, 'mt-3 divide-y divide-slate-200 dark:divide-slate-800']">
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
