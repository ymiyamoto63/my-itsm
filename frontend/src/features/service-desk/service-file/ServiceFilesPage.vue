<script setup lang="ts">
import { watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useServiceChoice } from '@/features/platform/department'
import AppPage from '@/shared/ui/AppPage.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import ServiceFiles from './ServiceFiles.vue'

const props = defineProps<{ itServiceKey?: string }>()

const { t } = useI18n()
const router = useRouter()
const { itServiceKey: preferred, itServices } = useServiceChoice('service-files')

watch(
  () => [props.itServiceKey ?? '', preferred.value] as const,
  async ([current, choice]) => {
    if (current === '' && choice !== '') {
      await router.replace({ name: 'service-files', params: { itServiceKey: choice } })
    } else if (current !== '' && current !== choice) {
      preferred.value = current
    }
  },
  { immediate: true },
)
</script>

<template>
  <AppPage width="full" :title="t('serviceFile.title')" :lead="t('serviceFile.pageLead')">
    <QueryState :queries="[itServices]">
      <nav
        :aria-label="t('serviceFile.itServices')"
        class="mt-6 flex flex-wrap gap-1 border-b border-line"
      >
        <RouterLink
          v-for="itService in itServices.data.value"
          :key="itService.key"
          :to="{ name: 'service-files', params: { itServiceKey: itService.key } }"
          :aria-current="itService.key === props.itServiceKey ? 'page' : undefined"
          class="-mb-px border-b-2 px-3 py-2 text-sm font-medium transition"
          :class="
            itService.key === props.itServiceKey
              ? 'border-primary text-primary-strong'
              : 'border-transparent text-muted hover:text-ink-soft'
          "
        >
          {{ itService.name }}
        </RouterLink>
      </nav>
      <ServiceFiles
        v-if="props.itServiceKey"
        :key="props.itServiceKey"
        :it-service-key="props.itServiceKey"
        class="mt-6"
      />
    </QueryState>
  </AppPage>
</template>
