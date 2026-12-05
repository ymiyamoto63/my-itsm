<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inlineInputClass, primaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  useAssignRequestTypeOption,
  useRequestTypeOption,
  useServiceOffering,
  useSupportDeskService,
} from './api'

const props = defineProps<{ supportDeskKey: string; requestTypeId: string }>()

const { t } = useI18n()
const current = useRequestTypeOption(
  () => props.supportDeskKey,
  () => props.requestTypeId,
)
const service = useSupportDeskService(() => props.supportDeskKey)
const offering = useServiceOffering(() => service.data.value?.id ?? '')
const options = computed(() => offering.data.value?.options ?? [])
const assign = useAssignRequestTypeOption(
  () => props.supportDeskKey,
  () => props.requestTypeId,
)
const optionId = ref('')

watch(
  () => current.data.value,
  (saved) => {
    optionId.value = saved?.option?.id ?? ''
  },
  { immediate: true },
)

function submit() {
  if (assign.isPending.value) return
  assign.mutate({ optionId: optionId.value === '' ? null : optionId.value })
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-labelledby="`type-option-${requestTypeId}`">
    <div>
      <h2 :id="`type-option-${requestTypeId}`" class="text-sm font-semibold">
        {{ t('contract.typeOption.title') }}
      </h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
        {{ t('contract.typeOption.lead') }}
      </p>
    </div>
    <QueryState :queries="[current, service]">
      <p v-if="options.length === 0" class="text-xs text-slate-500 dark:text-slate-400">
        {{ t('contract.typeOption.noOptions') }}
      </p>
      <form v-else class="flex flex-wrap items-center gap-2" @submit.prevent="submit">
        <select
          v-model="optionId"
          :class="[inlineInputClass, 'min-w-0 flex-1']"
          :aria-label="t('contract.typeOption.title')"
        >
          <option value="">{{ t('contract.typeOption.none') }}</option>
          <option v-for="option in options" :key="option.id" :value="option.id">
            {{ t('contract.typeOption.needs', { name: option.name }) }}
          </option>
        </select>
        <button type="submit" :class="primaryButtonClass" :disabled="assign.isPending.value">
          {{ t('contract.save') }}
        </button>
        <p v-if="assign.isSuccess.value" role="status" class="text-sm text-slate-500">
          {{ t('contract.typeOption.saved') }}
        </p>
        <p v-if="assign.isError.value" role="alert" class="text-sm text-red-600">
          {{ t('contract.failed') }}
        </p>
      </form>
    </QueryState>
  </section>
</template>
