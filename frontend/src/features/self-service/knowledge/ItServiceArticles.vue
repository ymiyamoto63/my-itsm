<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { formatDateTime } from '@/features/service-desk/request'
import { secondaryButtonClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { thumbnailUrl, useArticles, type Article } from './api'
import ArticleThumbnail from './ArticleThumbnail.vue'
import ArticleEditor from './ArticleEditor.vue'

const props = defineProps<{ itServiceKey: string }>()

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const articles = useArticles(() => props.itServiceKey)

const NEW = 'new'
const selectedId = computed(() =>
  typeof route.query.article === 'string' ? route.query.article : undefined,
)
const selected = computed<Article | null | undefined>(() => {
  if (selectedId.value === NEW) return null
  return articles.data.value?.find((article) => article.id === selectedId.value)
})

async function select(id: string | undefined) {
  await router.replace({ query: id === undefined ? {} : { article: id } })
}
</script>

<template>
  <QueryState :queries="[articles]">
    <div class="mt-6 grid gap-6 lg:grid-cols-[20rem_minmax(0,1fr)]">
      <div>
        <button type="button" :class="[secondaryButtonClass, 'w-full']" @click="select(NEW)">
          {{ t('knowledge.new') }}
        </button>
        <EmptyState
          v-if="articles.data.value?.length === 0"
          class="mt-3"
          :message="t('knowledge.none')"
        />
        <ul v-else class="mt-3 space-y-1" :aria-label="t('knowledge.articles')">
          <li v-for="article in articles.data.value" :key="article.id">
            <button
              type="button"
              class="w-full rounded-lg px-3 py-2 text-left text-sm transition hover:bg-white dark:hover:bg-slate-900"
              :class="
                article.id === selectedId
                  ? 'bg-white font-semibold shadow-xs ring-1 ring-slate-200 dark:bg-slate-900 dark:ring-slate-800'
                  : ''
              "
              :aria-current="article.id === selectedId ? 'true' : undefined"
              @click="select(article.id)"
            >
              <span class="flex items-start gap-3">
                <ArticleThumbnail
                  :src="thumbnailUrl(itServiceKey, article)"
                  class="mt-0.5 w-14 shrink-0 rounded ring-1 ring-slate-200 dark:ring-slate-800"
                />
                <span class="min-w-0">
                  <span class="block">{{ article.title }}</span>
                  <span
                    class="mt-0.5 flex flex-wrap items-center gap-x-2 gap-y-1 text-xs font-normal text-slate-500"
                  >
                    <span
                      class="rounded-full px-1.5 py-0.5"
                      :class="
                        article.published
                          ? 'bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-200'
                          : 'bg-slate-100 text-slate-600 dark:bg-slate-800 dark:text-slate-300'
                      "
                    >
                      {{ article.published ? t('knowledge.published') : t('knowledge.draft') }}
                    </span>
                    <span>{{ t(`knowledge.audience.${article.audience}`) }}</span>
                    {{ formatDateTime(article.updatedAt) }}
                    <span v-if="article.helpful + article.unhelpful > 0">
                      {{
                        t('knowledge.feedback.counts', {
                          helpful: article.helpful,
                          unhelpful: article.unhelpful,
                        })
                      }}
                    </span>
                  </span>
                </span>
              </span>
            </button>
          </li>
        </ul>
      </div>

      <ArticleEditor
        v-if="selected !== undefined"
        :it-service-key="itServiceKey"
        :article="selected"
        @saved="(article) => select(article.id)"
        @deleted="select(undefined)"
      />
      <EmptyState v-else :message="t('knowledge.pick')" />
    </div>
  </QueryState>
</template>
