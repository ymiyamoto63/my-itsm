<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inlineInputClass, primaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  useAssignRequestTypeService,
  useSupportDeskServices,
  useRequestTypeService,
  useServiceOffering,
} from './api'

const props = defineProps<{ supportDeskKey: string; requestTypeId: string }>()

const { t } = useI18n()
const current = useRequestTypeService(
  () => props.supportDeskKey,
  () => props.requestTypeId,
)
const services = useSupportDeskServices(() => props.supportDeskKey)
const assign = useAssignRequestTypeService(
  () => props.supportDeskKey,
  () => props.requestTypeId,
)
const serviceId = ref('')
const optionId = ref('')
const offering = useServiceOffering(serviceId)
const options = computed(() => (serviceId.value === '' ? [] : (offering.data.value?.options ?? [])))

watch(
  () => current.data.value,
  (saved) => {
    serviceId.value = saved?.service?.id ?? ''
    optionId.value = saved?.option?.id ?? ''
  },
  { immediate: true },
)

watch(serviceId, (chosen) => {
  if (chosen !== (current.data.value?.service?.id ?? '')) optionId.value = ''
})

function submit() {
  if (assign.isPending.value) return
  assign.mutate({
    serviceId: serviceId.value === '' ? null : serviceId.value,
    optionId: serviceId.value === '' || optionId.value === '' ? null : optionId.value,
  })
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
        <select
          v-if="options.length > 0"
          v-model="optionId"
          :class="[inlineInputClass, 'min-w-0 flex-1']"
          :aria-label="t('contract.typeService.option')"
        >
          <option value="">{{ t('contract.typeService.noOption') }}</option>
          <option v-for="option in options" :key="option.id" :value="option.id">
            {{ t('contract.typeService.needs', { name: option.name }) }}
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
