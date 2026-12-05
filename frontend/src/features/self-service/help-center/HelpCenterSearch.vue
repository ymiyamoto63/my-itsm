<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass } from '@/shared/ui/classes'
import { useDebounced } from '@/shared/ui/debounced'
import { SEARCH_LIMIT, useHelpCenterSearch } from './api'

const { t } = useI18n()
const typed = ref('')
const query = useDebounced(typed)
const search = useHelpCenterSearch(query)
const searching = computed(() => query.value.trim() !== '')
const results = computed(() => (searching.value ? search.data.value : undefined))
const empty = computed(
  () => results.value?.requestTypes.length === 0 && results.value.articles.length === 0,
)

function excerpt(body: string) {
  return body.length > 80 ? `${body.slice(0, 80)}…` : body
}
</script>

<template>
  <section class="mt-6">
    <input
      v-model="typed"
      type="search"
      :maxlength="SEARCH_LIMIT"
      :aria-label="t('helpCenter.search')"
      :placeholder="t('helpCenter.searchPlaceholder')"
      :class="[inputClass, 'py-3 text-base']"
    />
    <p
      v-if="empty"
      class="mt-3 rounded-2xl border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500 dark:border-slate-700"
    >
      {{ t('helpCenter.noMatch', { query: query.trim() }) }}
    </p>
    <div v-else-if="results" class="mt-4 grid gap-6 md:grid-cols-2">
      <section v-if="results.requestTypes.length > 0" aria-labelledby="help-center-types">
        <h2 id="help-center-types" class="text-sm font-semibold text-slate-500 dark:text-slate-400">
          {{ t('helpCenter.requestTypes') }}
        </h2>
        <ul :class="[cardClass, 'mt-2 divide-y divide-slate-200 dark:divide-slate-800']">
          <li v-for="type in results.requestTypes" :key="type.id">
            <RouterLink
              :to="{
                name: 'portal-new-request',
                params: { supportDeskKey: type.supportDesk.key, requestTypeId: type.id },
              }"
              class="block px-4 py-3 transition first:rounded-t-2xl last:rounded-b-2xl hover:bg-slate-50 dark:hover:bg-slate-800/50"
            >
              <span class="block font-medium">{{ type.name }}</span>
              <span class="block text-xs text-slate-500 dark:text-slate-400">
                {{ type.supportDesk.name
                }}<template v-if="type.group"> · {{ type.group }}</template>
              </span>
            </RouterLink>
          </li>
        </ul>
      </section>
      <section v-if="results.articles.length > 0" aria-labelledby="help-center-articles">
        <h2
          id="help-center-articles"
          class="text-sm font-semibold text-slate-500 dark:text-slate-400"
        >
          {{ t('helpCenter.articles') }}
        </h2>
        <ul :class="[cardClass, 'mt-2 divide-y divide-slate-200 dark:divide-slate-800']">
          <li v-for="article in results.articles" :key="article.id">
            <RouterLink
              :to="{
                name: 'portal-article',
                params: { supportDeskKey: article.supportDesk.key, articleId: article.id },
              }"
              class="block px-4 py-3 transition first:rounded-t-2xl last:rounded-b-2xl hover:bg-slate-50 dark:hover:bg-slate-800/50"
            >
              <span class="block font-medium">{{ article.title }}</span>
              <span class="block text-xs text-slate-500 dark:text-slate-400">
                {{ article.supportDesk.name }} · {{ excerpt(article.body) }}
              </span>
            </RouterLink>
          </li>
        </ul>
      </section>
    </div>
  </section>
</template>
