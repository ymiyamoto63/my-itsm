<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { formatDateTime } from '@/features/service-desk/request'
import QueryState from '@/shared/ui/QueryState.vue'
import { thumbnailUrl, useArticle } from './api'
import ArticleThumbnail from './ArticleThumbnail.vue'
import ArticleFeedback from './ArticleFeedback.vue'

const props = defineProps<{ supportDeskKey: string; articleId: string }>()

const { t } = useI18n()
const rated = ref(false)
const article = useArticle(
  () => props.supportDeskKey,
  () => props.articleId,
)
</script>

<template>
  <section class="mx-auto max-w-3xl px-6 py-8">
    <RouterLink
      :to="{ name: 'portal-support-desk', params: { supportDeskKey } }"
      class="text-sm text-slate-500 hover:text-slate-700 dark:text-slate-400"
    >
      ← {{ t('knowledge.backToSupportDesk') }}
    </RouterLink>
    <QueryState :queries="[article]">
      <article v-if="article.data.value" class="mt-3">
        <ArticleThumbnail
          :src="thumbnailUrl(supportDeskKey, article.data.value)"
          class="mb-6 rounded-2xl ring-1 ring-slate-200 dark:ring-slate-800"
        />
        <h1 class="text-2xl font-bold">{{ article.data.value.title }}</h1>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('knowledge.updatedAt', { time: formatDateTime(article.data.value.updatedAt) }) }}
        </p>
        <div class="mt-6 leading-relaxed whitespace-pre-wrap">{{ article.data.value.body }}</div>
        <div class="mt-10 border-t border-slate-200 pt-5 dark:border-slate-800">
          <p v-if="rated" role="status" class="text-sm text-slate-600 dark:text-slate-300">
            {{ t('knowledge.feedback.thanks') }}
          </p>
          <ArticleFeedback
            v-else
            :support-desk-key="supportDeskKey"
            :article-id="articleId"
            @rated="rated = true"
          />
        </div>
      </article>
    </QueryState>
  </section>
</template>
