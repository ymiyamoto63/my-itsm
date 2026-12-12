<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import ChoiceField, { type Choice } from '@/shared/ui/ChoiceField.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import SideCard from '@/shared/ui/SideCard.vue'
import { inputClass, quietButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import {
  REFERENCE_LIMIT,
  useClearVendorTicket,
  useRecordVendorTicket,
  useVendors,
  useVendorTicket,
} from './api'

const props = defineProps<{ requestKey: string }>()

const { t } = useI18n()
const vendors = useVendors()
const ticket = useVendorTicket(() => props.requestKey)
const record = useRecordVendorTicket(() => props.requestKey)
const clear = useClearVendorTicket(() => props.requestKey)

const vendorId = ref<string | null>(null)
const reference = ref('')

watch(
  () => ticket.data.value,
  (current) => {
    vendorId.value = current?.vendor?.id ?? null
    reference.value = current?.reference ?? ''
  },
  { immediate: true },
)

const choices = computed<Choice<string>[]>(() => [
  { value: null, label: t('vendor.card.unset') },
  ...(vendors.data.value ?? []).map((vendor) => ({ value: vendor.id, label: vendor.name })),
])
const contact = computed(
  () => vendors.data.value?.find((vendor) => vendor.id === vendorId.value)?.contact ?? '',
)
const summary = computed(() => {
  const current = ticket.data.value
  if (current?.vendor === null || current === undefined) return t('vendor.card.unset')
  return t('vendor.card.summary', { name: current.vendor.name, reference: current.reference })
})
const failed = computed(() => record.isError.value || clear.isError.value)

function save() {
  if (vendorId.value === null) return
  clear.reset()
  record.mutate({ vendorId: vendorId.value, reference: reference.value })
}

function unset() {
  record.reset()
  clear.mutate(undefined)
}
</script>

<template>
  <QueryState :queries="[ticket, vendors]">
    <SideCard
      :title="t('vendor.card.title')"
      :lead="t('vendor.card.lead')"
      fold-id="vendor"
      :summary="summary"
    >
      <p v-if="vendors.data.value?.length === 0" class="text-sm text-muted">
        {{ t('vendor.card.noVendors') }}
      </p>
      <form v-else class="space-y-3" @submit.prevent="save">
        <div class="space-y-1">
          <label for="vendor-choice" class="block text-xs font-medium">
            {{ t('vendor.card.vendor') }}
          </label>
          <ChoiceField
            id="vendor-choice"
            v-model="vendorId"
            :label="t('vendor.card.vendor')"
            :choices="choices"
          >
            <template #choice="{ choice }">
              <span :class="['truncate', choice.value === null && 'text-muted']">{{
                choice.label
              }}</span>
            </template>
          </ChoiceField>
          <p v-if="contact !== ''" class="text-xs wrap-anywhere text-muted">{{ contact }}</p>
        </div>
        <div class="space-y-1">
          <label for="vendor-reference" class="block text-xs font-medium">
            {{ t('vendor.card.reference') }}
          </label>
          <input
            id="vendor-reference"
            v-model="reference"
            :maxlength="REFERENCE_LIMIT"
            :class="inputClass"
          />
        </div>
        <div class="flex flex-wrap gap-2">
          <button
            type="submit"
            :class="secondaryButtonClass"
            :disabled="vendorId === null || record.isPending.value"
          >
            {{ t('vendor.card.save') }}
          </button>
          <button
            v-if="ticket.data.value?.vendor"
            type="button"
            :class="quietButtonClass"
            :disabled="clear.isPending.value"
            @click="unset"
          >
            {{ t('vendor.card.clear') }}
          </button>
        </div>
        <p v-if="failed" role="alert" class="text-sm text-danger">{{ t('vendor.card.failed') }}</p>
      </form>
    </SideCard>
  </QueryState>
</template>
