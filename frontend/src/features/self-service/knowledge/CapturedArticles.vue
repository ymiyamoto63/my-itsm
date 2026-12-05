<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { isOpen, type ServiceRequest } from '@/features/service-desk/request'
import { cardClass, secondaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { MAX_CAPTURED, useCaptureArticle, useCapturedArticles } from './api'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const router = useRouter()
const captured = useCapturedArticles(() => props.request.key)
const capture = useCaptureArticle(
  () => props.request.key,
  () => props.request.supportDeskKey,
)
const resolved = computed(() => !isOpen(props.request.status.category))
const full = computed(() => (captured.data.value ?? []).length >= MAX_CAPTURED)

function open(id: string) {
  void router.push({
    name: 'knowledge',
    params: { supportDeskKey: props.request.supportDeskKey },
    query: { article: id },
  })
}

function make() {
  capture.mutate(undefined, {
    onSuccess: (article) => {
      open(article.id)
    },
  })
}
</script>

<template>
  <section :class="[cardClass, 'p-4']" :aria-labelledby="`captured-${request.key}`">
    <h2 :id="`captured-${request.key}`" class="text-sm font-semibold">
      {{ t('knowledge.capture.title') }}
    </h2>
    <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
      {{ resolved ? t('knowledge.capture.lead') : t('knowledge.capture.notResolved') }}
    </p>
    <QueryState :queries="[captured]">
      <ul v-if="captured.data.value && captured.data.value.length > 0" class="mt-2 space-y-1">
        <li v-for="article in captured.data.value" :key="article.id">
          <button
            type="button"
            class="text-left text-sm text-brand-700 hover:underline dark:text-brand-100"
            @click="open(article.id)"
          >
            {{ article.title }}
          </button>
          <span class="ml-1 text-xs text-slate-500 dark:text-slate-400">
            ({{ article.published ? t('knowledge.published') : t('knowledge.draft') }})
          </span>
        </li>
      </ul>
    </QueryState>
    <button
      v-if="resolved"
      type="button"
      :class="[secondaryButtonClass, 'mt-3']"
      :disabled="capture.isPending.value || full"
      @click="make"
    >
      {{ t('knowledge.capture.make') }}
    </button>
    <p v-if="full" class="mt-2 text-xs text-slate-500 dark:text-slate-400">
      {{ t('knowledge.capture.full', { count: MAX_CAPTURED }) }}
    </p>
    <p v-if="capture.isError.value" role="alert" class="mt-2 text-xs text-red-600">
      {{ t('knowledge.capture.failed') }}
    </p>
  </section>
</template>
