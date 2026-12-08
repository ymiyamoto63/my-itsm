<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { formatDateTime } from '@/features/service-desk/request'
import QueryState from '@/shared/ui/QueryState.vue'
import { thumbnailUrl, useArticle } from './api'
import ArticleThumbnail from './ArticleThumbnail.vue'
import ArticleFeedback from './ArticleFeedback.vue'
import AppPage from '@/shared/ui/AppPage.vue'

const props = defineProps<{ itServiceKey: string; articleId: string }>()

const { t } = useI18n()
const rated = ref(false)
const article = useArticle(
  () => props.itServiceKey,
  () => props.articleId,
)
</script>

<template>
  <AppPage
    width="narrow"
    :heading="article.data.value?.title ?? ''"
    :back="{
      to: { name: 'portal-it-service', params: { itServiceKey } },
      label: t('knowledge.backToItService'),
    }"
  >
    <QueryState :queries="[article]" :not-found="t('knowledge.articleNotFound')">
      <article v-if="article.data.value" class="mt-3">
        <ArticleThumbnail
          :src="thumbnailUrl(itServiceKey, article.data.value)"
          class="mb-6 rounded-2xl ring-1 ring-line"
        />
        <h1 class="text-2xl font-bold">{{ article.data.value.title }}</h1>
        <p class="mt-1 text-sm text-muted">
          {{ t('knowledge.updatedAt', { time: formatDateTime(article.data.value.updatedAt) }) }}
        </p>
        <div class="mt-6 leading-relaxed whitespace-pre-wrap">{{ article.data.value.body }}</div>
        <div class="mt-10 border-t border-line pt-5">
          <p v-if="rated" role="status" class="text-sm text-secondary">
            {{ t('knowledge.feedback.thanks') }}
          </p>
          <ArticleFeedback
            v-else
            :it-service-key="itServiceKey"
            :article-id="articleId"
            @rated="rated = true"
          />
        </div>
      </article>
    </QueryState>
  </AppPage>
</template>
