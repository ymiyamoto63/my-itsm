<script setup lang="ts">
import { ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inlineInputClass, primaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useAssignRequestTypeService, useHelpDeskServices, useRequestTypeService } from './api'

const props = defineProps<{ projectKey: string; requestTypeId: string }>()

const { t } = useI18n()
const current = useRequestTypeService(
  () => props.projectKey,
  () => props.requestTypeId,
)
const services = useHelpDeskServices(() => props.projectKey)
const assign = useAssignRequestTypeService(
  () => props.projectKey,
  () => props.requestTypeId,
)
const serviceId = ref('')

watch(
  () => current.data.value,
  (saved) => {
    serviceId.value = saved?.service?.id ?? ''
  },
  { immediate: true },
)

function submit() {
  if (assign.isPending.value) return
  assign.mutate(serviceId.value === '' ? null : serviceId.value)
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-labelledby="`type-service-${requestTypeId}`">
    <div>
      <h2 :id="`type-service-${requestTypeId}`" class="text-sm font-semibold">
        {{ t('contract.typeService.title') }}
      </h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
        {{ t('contract.typeService.lead') }}
      </p>
    </div>
    <QueryState :queries="[current, services]">
      <form class="flex flex-wrap items-center gap-2" @submit.prevent="submit">
        <select
          v-model="serviceId"
          :class="[inlineInputClass, 'min-w-0 flex-1']"
          :aria-label="t('contract.typeService.title')"
        >
          <option value="">{{ t('contract.typeService.none') }}</option>
          <option
            v-for="service in services.data.value ?? []"
            :key="service.id"
            :value="service.id"
          >
            {{ service.name }}
          </option>
        </select>
        <button type="submit" :class="primaryButtonClass" :disabled="assign.isPending.value">
          {{ t('contract.save') }}
        </button>
        <p v-if="assign.isSuccess.value" role="status" class="text-sm text-slate-500">
          {{ t('contract.typeService.saved') }}
        </p>
        <p v-if="assign.isError.value" role="alert" class="text-sm text-red-600">
          {{ t('contract.failed') }}
        </p>
      </form>
      <p
        v-if="(services.data.value ?? []).length === 0"
        class="text-xs text-slate-500 dark:text-slate-400"
      >
        {{ t('contract.typeService.noServices') }}
      </p>
    </QueryState>
  </section>
</template>
