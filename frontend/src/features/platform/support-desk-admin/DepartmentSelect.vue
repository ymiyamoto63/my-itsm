<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { inputClass } from '@/shared/ui/classes'
import { useDepartments } from '@/features/platform/department'

defineProps<{ id: string }>()
const departmentId = defineModel<string>({ required: true })

const { t } = useI18n()
const departments = useDepartments()
</script>

<template>
  <div class="space-y-1.5">
    <label :for="id" class="block text-sm font-medium">
      {{ t('supportDeskAdmin.department') }}
    </label>
    <select :id="id" v-model="departmentId" :class="inputClass" required>
      <option value="" disabled>{{ t('supportDeskAdmin.chooseDepartment') }}</option>
      <option
        v-for="department in departments.data.value"
        :key="department.id"
        :value="department.id"
      >
        {{ department.name }}
      </option>
    </select>
    <p class="text-xs text-slate-500 dark:text-slate-400">
      {{ t('supportDeskAdmin.departmentHint') }}
    </p>
  </div>
</template>
