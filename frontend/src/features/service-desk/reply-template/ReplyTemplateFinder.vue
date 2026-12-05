<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass, quietButtonClass } from '@/shared/ui/classes'
import { useRequestTemplates } from './api'

const props = defineProps<{ requestKey: string; supportDeskKey: string }>()
const emit = defineEmits<{ pick: [body: string] }>()

const { t } = useI18n()
const typed = ref('')
const templates = useRequestTemplates(() => props.requestKey)
const matching = computed(() => {
  const words = typed.value
    .toLowerCase()
    .split(/\s+/)
    .filter((word) => word !== '')
  return (templates.data.value ?? [])
    .filter((template) => {
      const text = `${template.name}\n${template.body}`.toLowerCase()
      return words.every((word) => text.includes(word))
    })
    .slice(0, 5)
})
</script>

<template>
  <section :class="[cardClass, 'p-4']" :aria-labelledby="`templates-${requestKey}`">
    <div class="flex items-baseline justify-between gap-2">
      <h2 :id="`templates-${requestKey}`" class="text-sm font-semibold">
        {{ t('replyTemplate.finder.title') }}
      </h2>
      <RouterLink
        :to="{ name: 'reply-templates', params: { supportDeskKey } }"
        class="text-xs text-brand-700 hover:underline dark:text-brand-100"
      >
        {{ t('replyTemplate.finder.manage') }}
      </RouterLink>
    </div>
    <input
      v-model="typed"
      type="search"
      :aria-label="t('replyTemplate.finder.search')"
      :placeholder="t('replyTemplate.finder.search')"
      :class="[inputClass, 'mt-3']"
    />
    <p v-if="matching.length === 0" class="mt-3 text-sm text-slate-500 dark:text-slate-400">
      {{
        typed.trim() === ''
          ? t('replyTemplate.finder.none')
          : t('replyTemplate.finder.noMatch', { query: typed.trim() })
      }}
    </p>
    <ul v-else class="mt-2 divide-y divide-slate-200 text-sm dark:divide-slate-800">
      <li v-for="template in matching" :key="template.id" class="flex items-center gap-2 py-2">
        <span class="min-w-0 flex-1 truncate" :title="template.body">{{ template.name }}</span>
        <button
          type="button"
          :class="[quietButtonClass, 'shrink-0']"
          :aria-label="t('replyTemplate.finder.pasteLabel', { name: template.name })"
          @click="emit('pick', template.body)"
        >
          {{ t('replyTemplate.finder.paste') }}
        </button>
      </li>
    </ul>
  </section>
</template>
