<script setup lang="ts">
import { watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useItServices } from '@/features/platform/it-service'
import QueryState from '@/shared/ui/QueryState.vue'
import { placeholders } from './placeholders'
import ItServiceTemplates from './ItServiceTemplates.vue'

const props = defineProps<{ itServiceKey?: string }>()

const { t } = useI18n()
const router = useRouter()
const itServices = useItServices()

watch(
  () => itServices.data.value,
  async (all) => {
    const first = all?.[0]
    if ((props.itServiceKey ?? '') === '' && first !== undefined) {
      await router.replace({ name: 'reply-templates', params: { itServiceKey: first.key } })
    }
  },
  { immediate: true },
)
import AppPage from '@/shared/ui/AppPage.vue'
</script>

<template>
  <AppPage :title="t('replyTemplate.title')" :lead="t('replyTemplate.lead')">
    <template #lead>
      <p class="mt-1 max-w-3xl text-sm text-slate-500 dark:text-slate-400">
        {{ t('replyTemplate.placeholders', { list: placeholders.join('・') }) }}
      </p>
    </template>

    <QueryState :queries="[itServices]">
      <nav
        :aria-label="t('replyTemplate.itServices')"
        class="mt-6 flex flex-wrap gap-1 border-b border-slate-200 dark:border-slate-800"
      >
        <RouterLink
          v-for="itService in itServices.data.value"
          :key="itService.key"
          :to="{ name: 'reply-templates', params: { itServiceKey: itService.key } }"
          :aria-current="itService.key === props.itServiceKey ? 'page' : undefined"
          class="-mb-px border-b-2 px-3 py-2 text-sm font-medium transition"
          :class="
            itService.key === props.itServiceKey
              ? 'border-brand-600 text-brand-700 dark:text-brand-100'
              : 'border-transparent text-slate-500 hover:text-slate-700 dark:text-slate-400'
          "
        >
          {{ itService.name }}
        </RouterLink>
      </nav>

      <ItServiceTemplates v-if="itServiceKey" :key="itServiceKey" :it-service-key="itServiceKey" />
    </QueryState>
  </AppPage>
</template>
