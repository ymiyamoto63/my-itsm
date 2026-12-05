<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass } from '@/shared/ui/classes'
import { useDebounced } from '@/shared/ui/debounced'
import { thumbnailUrl, useArticles } from './api'
import ArticleThumbnail from './ArticleThumbnail.vue'

const props = defineProps<{ supportDeskKey: string }>()

const { t } = useI18n()
const typed = ref('')
const query = useDebounced(typed)
const articles = useArticles(() => props.supportDeskKey, query)
const everything = useArticles(() => props.supportDeskKey)
const published = computed(() => articles.data.value?.filter((article) => article.published) ?? [])
const hasArticles = computed(
  () => everything.data.value?.some((article) => article.published) ?? false,
)
</script>

<template>
  <section v-if="hasArticles" :aria-labelledby="`articles-${supportDeskKey}`">
    <div class="flex flex-wrap items-center justify-between gap-3">
      <h2
        :id="`articles-${supportDeskKey}`"
        class="text-sm font-semibold text-slate-500 dark:text-slate-400"
      >
        {{ t('knowledge.portalHeading') }}
      </h2>
      <input
        v-model="typed"
        type="search"
        :aria-label="t('knowledge.search')"
        :placeholder="t('knowledge.searchPlaceholder')"
        :class="[inputClass, 'sm:w-72']"
      />
    </div>
    <p
      v-if="published.length === 0"
      class="mt-3 rounded-2xl border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500 dark:border-slate-700"
    >
      {{ t('knowledge.noMatch', { query }) }}
    </p>
    <ul v-else class="mt-3 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
      <li v-for="article in published" :key="article.id">
        <RouterLink
          :to="{ name: 'portal-article', params: { supportDeskKey, articleId: article.id } }"
          :class="[
            cardClass,
            'group block h-full overflow-hidden transition hover:border-brand-500/40 hover:shadow-md',
          ]"
        >
          <ArticleThumbnail :src="thumbnailUrl(supportDeskKey, article)" />
          <span class="block px-4 pt-3 pb-4">
            <span
              class="block font-medium group-hover:text-brand-700 dark:group-hover:text-brand-100"
            >
              {{ article.title }}
            </span>
            <span class="mt-1 line-clamp-2 text-sm text-slate-500 dark:text-slate-400">
              {{ article.body }}
            </span>
          </span>
        </RouterLink>
      </li>
    </ul>
  </section>
</template>
