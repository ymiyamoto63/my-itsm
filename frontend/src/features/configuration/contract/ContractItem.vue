<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { inlineInputClass, quietButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'
import {
  type Contract,
  type Terms,
  useChangeContract,
  useChangeTerms,
  useDeleteContract,
} from './api'
import ContractPeriod from './ContractPeriod.vue'
import ContractTermsFields from './ContractTermsFields.vue'
import ContractTermsSummary from './ContractTermsSummary.vue'

const props = defineProps<{ contract: Contract; title: string; detail: string }>()

const { t } = useI18n()
const change = useChangeContract()
const changeTerms = useChangeTerms()
const deletion = useDeleteContract()
const editing = ref<'period' | 'terms'>()
const editedTerms = ref<Terms>({ planId: '', optionIds: [] })
const editedStart = ref('')
const editedEnd = ref('')

const error = computed(() => {
  const failure = change.error.value ?? changeTerms.error.value ?? deletion.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('contract.failed')
})

function startEditingTerms() {
  editing.value = 'terms'
  editedTerms.value = {
    planId: props.contract.plan.id,
    optionIds: props.contract.options.filter((option) => option.added).map((option) => option.id),
  }
}

function saveTerms() {
  changeTerms.mutate(
    { id: props.contract.id, terms: editedTerms.value },
    {
      onSuccess: () => {
        editing.value = undefined
      },
    },
  )
}

function startEditingPeriod() {
  editing.value = 'period'
  editedStart.value = props.contract.startsOn
  editedEnd.value = props.contract.endsOn ?? ''
}

function savePeriod() {
  change.mutate(
    {
      id: props.contract.id,
      period: {
        startsOn: editedStart.value,
        endsOn: editedEnd.value === '' ? null : editedEnd.value,
      },
    },
    {
      onSuccess: () => {
        editing.value = undefined
      },
    },
  )
}

async function remove() {
  const confirmed = await confirmAction({
    message: t('contract.deleteConfirm', { name: props.title }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deletion.mutate(props.contract.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: props.title }))
    },
  })
}
</script>

<template>
  <li class="space-y-2 py-2">
    <div class="flex flex-wrap items-center gap-x-3 gap-y-1">
      <span class="font-medium">{{ title }}</span>
      <span class="text-muted">{{ detail }}</span>
      <ContractPeriod :period="contract" class="ml-auto" />
      <button
        type="button"
        :class="quietButtonClass"
        :aria-label="t('contract.changeTermsLabel', { name: title })"
        @click="startEditingTerms"
      >
        {{ t('contract.changeTerms') }}
      </button>
      <button
        type="button"
        :class="quietButtonClass"
        :aria-label="t('contract.changeLabel', { name: title })"
        @click="startEditingPeriod"
      >
        {{ t('contract.change') }}
      </button>
      <button
        type="button"
        :class="quietButtonClass"
        :aria-label="t('contract.deleteLabel', { name: title })"
        :disabled="deletion.isPending.value"
        @click="remove"
      >
        {{ t('contract.delete') }}
      </button>
    </div>
    <ContractTermsSummary :contract="contract" />
    <p v-if="error" role="alert" class="text-sm text-danger">{{ error }}</p>
    <form v-if="editing === 'terms'" class="space-y-2" @submit.prevent="saveTerms">
      <ContractTermsFields
        v-model:plan-id="editedTerms.planId"
        v-model:option-ids="editedTerms.optionIds"
        :service-id="contract.service.id"
      />
      <div class="flex gap-2">
        <button
          type="submit"
          :class="secondaryButtonClass"
          :disabled="editedTerms.planId === '' || changeTerms.isPending.value"
        >
          {{ t('contract.save') }}
        </button>
        <button type="button" :class="quietButtonClass" @click="editing = undefined">
          {{ t('contract.cancel') }}
        </button>
      </div>
    </form>
    <form
      v-if="editing === 'period'"
      class="flex flex-wrap items-end gap-2"
      @submit.prevent="savePeriod"
    >
      <label class="space-y-1 text-xs font-medium">
        <span class="block">{{ t('contract.startsOn') }}</span>
        <input v-model="editedStart" type="date" required :class="inlineInputClass" />
      </label>
      <label class="space-y-1 text-xs font-medium">
        <span class="block">{{ t('contract.endsOn') }}</span>
        <input v-model="editedEnd" type="date" :min="editedStart" :class="inlineInputClass" />
      </label>
      <button
        type="submit"
        :class="secondaryButtonClass"
        :disabled="editedStart === '' || change.isPending.value"
      >
        {{ t('contract.save') }}
      </button>
      <button type="button" :class="quietButtonClass" @click="editing = undefined">
        {{ t('contract.cancel') }}
      </button>
    </form>
  </li>
</template>
