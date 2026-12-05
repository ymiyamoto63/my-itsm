<script setup lang="ts">
import { computed, ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { useStaff } from '@/features/service-desk/request'
import { HttpError } from '@/shared/api/http'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { DEPARTMENT_NAME_LIMIT, type DepartmentBody } from './api'

const props = defineProps<{
  initial: DepartmentBody
  saving: boolean
  error: Error | null
}>()
const emit = defineEmits<{ save: [body: DepartmentBody]; cancel: [] }>()

const { t } = useI18n()
const id = useId()
const staff = useStaff()
const name = ref(props.initial.name)
const memberIds = ref<string[]>([...props.initial.memberIds])
const headId = ref(props.initial.headId ?? '')
const members = computed(() =>
  (staff.data.value ?? []).filter((person) => memberIds.value.includes(person.id)),
)

function save() {
  if (name.value.trim() === '') return
  const head = memberIds.value.includes(headId.value) ? headId.value : null
  emit('save', { name: name.value, headId: head, memberIds: memberIds.value })
}
</script>

<template>
  <form class="space-y-3" @submit.prevent="save">
    <div class="space-y-1.5">
      <label :for="`${id}-name`" class="block text-sm font-medium">
        {{ t('department.name') }}
      </label>
      <input
        :id="`${id}-name`"
        v-model="name"
        required
        :maxlength="DEPARTMENT_NAME_LIMIT"
        :class="inputClass"
      />
    </div>
    <fieldset class="space-y-1.5">
      <legend class="text-sm font-medium">{{ t('department.members') }}</legend>
      <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('department.membersHint') }}</p>
      <div class="grid gap-1 sm:grid-cols-2">
        <label
          v-for="person in staff.data.value"
          :key="person.id"
          class="flex items-center gap-2 text-sm"
        >
          <input v-model="memberIds" type="checkbox" :value="person.id" />
          {{ person.displayName }}
        </label>
      </div>
    </fieldset>
    <div class="space-y-1.5">
      <label :for="`${id}-head`" class="block text-sm font-medium">
        {{ t('department.head') }}
      </label>
      <select :id="`${id}-head`" v-model="headId" :class="inputClass">
        <option value="">{{ t('department.noHead') }}</option>
        <option v-for="person in members" :key="person.id" :value="person.id">
          {{ person.displayName }}
        </option>
      </select>
    </div>
    <p v-if="error" role="alert" class="text-sm text-red-600">
      {{
        error instanceof HttpError && error.status === 409
          ? t('department.inUse')
          : t('department.failed')
      }}
    </p>
    <div class="flex justify-end gap-2">
      <button type="button" :class="secondaryButtonClass" @click="emit('cancel')">
        {{ t('department.cancel') }}
      </button>
      <button type="submit" :class="primaryButtonClass" :disabled="saving">
        {{ saving ? t('department.saving') : t('department.save') }}
      </button>
    </div>
  </form>
</template>
