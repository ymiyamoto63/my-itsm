<script setup lang="ts">
import { ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { CompanyMonthlyReport } from '@/features/analytics/monthly-report'
import { CompanyMaintenanceWindows } from '@/features/itsm/maintenance-window'
import { CompanyContracts } from '@/features/configuration/contract'
import { cardClass, inputClass, secondaryButtonClass } from '@/shared/ui/classes'
import { type CustomerCompany, useDeleteCompany, useRenameCompany } from './api'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

const props = defineProps<{ company: CustomerCompany }>()
const emit = defineEmits<{ deleted: []; failed: [error: Error] }>()

const { t } = useI18n()
const rename = useRenameCompany()
const deleteCompany = useDeleteCompany()
const editedName = ref('')

watch(
  () => props.company.name,
  (name) => {
    editedName.value = name
  },
  { immediate: true },
)

function save() {
  rename.mutate(
    { id: props.company.id, name: editedName.value.trim() },
    {
      onError: (error) => {
        emit('failed', error)
      },
    },
  )
}

async function remove() {
  const { name } = props.company
  const confirmed = await confirmAction({
    message: t('organization.company.deleteConfirm', { name }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deleteCompany.mutate(props.company.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name }))
      emit('deleted')
    },
    onError: (error) => {
      emit('failed', error)
    },
  })
}
</script>

<template>
  <div :class="[cardClass, 'space-y-6 p-5']">
    <form class="flex flex-wrap items-end gap-2" @submit.prevent="save">
      <div class="min-w-64 flex-1 space-y-1.5">
        <label for="company-name" class="block text-sm font-medium">
          {{ t('organization.company.name') }}
        </label>
        <input id="company-name" v-model="editedName" :class="inputClass" />
      </div>
      <button
        type="submit"
        :class="secondaryButtonClass"
        :disabled="
          editedName.trim() === '' || editedName.trim() === company.name || rename.isPending.value
        "
      >
        {{ t('organization.rename') }}
      </button>
      <button
        type="button"
        :class="[secondaryButtonClass, 'text-danger ']"
        :disabled="company.organizations.length > 0 || deleteCompany.isPending.value"
        @click="remove"
      >
        {{ t('organization.company.delete') }}
      </button>
    </form>
    <p v-if="company.organizations.length > 0" class="text-sm text-muted">
      {{ t('organization.company.notEmpty', { count: company.organizations.length }) }}
    </p>
    <p v-else class="text-sm text-muted">
      {{ t('organization.company.empty') }}
    </p>
    <CompanyContracts
      :company-id="company.id"
      :company-name="company.name"
      :organizations="company.organizations"
    />
    <CompanyMaintenanceWindows :company-id="company.id" />
    <CompanyMonthlyReport :company-id="company.id" :company-name="company.name" />
  </div>
</template>
