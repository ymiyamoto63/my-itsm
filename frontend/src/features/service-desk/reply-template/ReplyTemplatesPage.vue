<script setup lang="ts">
import { watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useSupportDesks } from '@/features/platform/support-desk'
import QueryState from '@/shared/ui/QueryState.vue'
import { placeholders } from './placeholders'
import SupportDeskTemplates from './SupportDeskTemplates.vue'

const props = defineProps<{ supportDeskKey?: string }>()

const { t } = useI18n()
const router = useRouter()
const supportDesks = useSupportDesks()

watch(
  () => supportDesks.data.value,
  async (all) => {
    const first = all?.[0]
    if ((props.supportDeskKey ?? '') === '' && first !== undefined) {
      await router.replace({ name: 'reply-templates', params: { supportDeskKey: first.key } })
    }
  },
  { immediate: true },
)
</script>

<template>
  <section class="mx-auto max-w-4xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('replyTemplate.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('replyTemplate.lead') }}</p>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
      {{ t('replyTemplate.placeholders', { list: placeholders.join('・') }) }}
    </p>

    <QueryState :queries="[supportDesks]">
      <nav
        :aria-label="t('replyTemplate.supportDesks')"
        class="mt-6 flex flex-wrap gap-1 border-b border-slate-200 dark:border-slate-800"
      >
        <RouterLink
          v-for="supportDesk in supportDesks.data.value"
          :key="supportDesk.key"
          :to="{ name: 'reply-templates', params: { supportDeskKey: supportDesk.key } }"
          :aria-current="supportDesk.key === props.supportDeskKey ? 'page' : undefined"
          class="-mb-px border-b-2 px-3 py-2 text-sm font-medium transition"
          :class="
            supportDesk.key === props.supportDeskKey
              ? 'border-brand-600 text-brand-700 dark:text-brand-100'
              : 'border-transparent text-slate-500 hover:text-slate-700 dark:text-slate-400'
          "
        >
          {{ supportDesk.name }}
        </RouterLink>
      </nav>

      <SupportDeskTemplates
        v-if="supportDeskKey"
        :key="supportDeskKey"
        :support-desk-key="supportDeskKey"
      />
    </QueryState>
  </section>
</template>
