<script setup lang="ts">
import { computed, ref, toRef } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass } from '@/shared/ui/classes'
import ArticleFeedback from './ArticleFeedback.vue'
import { useArticleSuggestions } from './api'
import { useDebounced } from './debounced'

const props = defineProps<{ projectKey: string; text: string }>()
const emit = defineEmits<{ solved: [] }>()

const { t } = useI18n()
const text = useDebounced(toRef(props, 'text'), 400)
const suggestions = useArticleSuggestions(() => props.projectKey, text)
const dismissed = ref(new Set<string>())
const shown = computed(() =>
  (suggestions.data.value ?? []).filter((article) => !dismissed.value.has(article.id)),
)
const openId = ref<string>()

function rated(id: string, helpful: boolean) {
  if (helpful) {
    emit('solved')
    return
  }
  dismissed.value = new Set([...dismissed.value, id])
}
</script>

<template>
  <aside
    v-if="shown.length > 0"
    :class="[cardClass, 'p-5']"
    aria-labelledby="suggested-articles"
    aria-live="polite"
  >
    <h2 id="suggested-articles" class="text-sm font-semibold">
      {{ t('knowledge.suggestions.title') }}
    </h2>
    <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
      {{ t('knowledge.suggestions.lead') }}
    </p>
    <ul class="mt-3 space-y-2">
      <li
        v-for="article in shown"
        :key="article.id"
        class="rounded-lg border border-slate-200 dark:border-slate-800"
      >
        <button
          type="button"
          class="w-full px-3 py-2 text-left text-sm font-medium"
          :aria-expanded="openId === article.id"
          @click="openId = openId === article.id ? undefined : article.id"
        >
          {{ article.title }}
        </button>
        <div
          v-if="openId === article.id"
          class="border-t border-slate-200 px-3 py-3 dark:border-slate-800"
        >
          <p class="max-h-64 overflow-y-auto text-sm leading-relaxed whitespace-pre-wrap">
            {{ article.body }}
          </p>
          <ArticleFeedback
            class="mt-3"
            :project-key="projectKey"
            :article-id="article.id"
            @rated="(helpful) => rated(article.id, helpful)"
          >
            <template #default
              ><span class="sr-only">{{ article.title }}</span></template
            >
            <template #yes>{{ t('knowledge.suggestions.solved') }}</template>
            <template #no>{{ t('knowledge.suggestions.notSolved') }}</template>
          </ArticleFeedback>
        </div>
      </li>
    </ul>
  </aside>
</template>
