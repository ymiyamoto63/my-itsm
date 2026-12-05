<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass, quietButtonClass } from '@/shared/ui/classes'
import { useArticles, type Article } from './api'
import { useDebounced } from '@/shared/ui/debounced'

const props = defineProps<{ supportDeskKey: string }>()
const emit = defineEmits<{ pick: [reference: string] }>()

const { t } = useI18n()
const typed = ref('')
const query = useDebounced(typed)
const articles = useArticles(() => props.supportDeskKey, query)
const published = computed(
  () => articles.data.value?.filter((article) => article.published).slice(0, 5) ?? [],
)

function referenceTo(article: Article) {
  const path = `/portal/${encodeURIComponent(props.supportDeskKey)}/articles/${article.id}`
  return `${article.title}\n${window.location.origin}${path}`
}
</script>

<template>
  <section :class="[cardClass, 'p-4']" :aria-labelledby="`finder-${supportDeskKey}`">
    <h2 :id="`finder-${supportDeskKey}`" class="text-sm font-semibold">
      {{ t('knowledge.finder.title') }}
    </h2>
    <input
      v-model="typed"
      type="search"
      :aria-label="t('knowledge.search')"
      :placeholder="t('knowledge.searchPlaceholder')"
      :class="[inputClass, 'mt-3']"
    />
    <p v-if="published.length === 0" class="mt-3 text-sm text-slate-500 dark:text-slate-400">
      {{ query.trim() === '' ? t('knowledge.finder.none') : t('knowledge.noMatch', { query }) }}
    </p>
    <ul v-else class="mt-2 divide-y divide-slate-200 text-sm dark:divide-slate-800">
      <li v-for="article in published" :key="article.id" class="flex items-center gap-2 py-2">
        <RouterLink
          :to="{ name: 'portal-article', params: { supportDeskKey, articleId: article.id } }"
          target="_blank"
          class="min-w-0 flex-1 truncate hover:underline"
        >
          {{ article.title }}
        </RouterLink>
        <button
          type="button"
          :class="[quietButtonClass, 'shrink-0']"
          :aria-label="t('knowledge.finder.pasteLabel', { title: article.title })"
          @click="emit('pick', referenceTo(article))"
        >
          {{ t('knowledge.finder.paste') }}
        </button>
      </li>
    </ul>
  </section>
</template>
