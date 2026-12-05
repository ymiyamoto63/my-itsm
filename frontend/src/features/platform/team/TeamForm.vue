<script setup lang="ts">
import { computed, ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { useDepartments } from '@/features/platform/department'
import { useRequestTypes, useSupportDesk } from '@/features/platform/support-desk'
import { useStaff } from '@/features/service-desk/request'
import { HttpError } from '@/shared/api/http'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { assignmentMethods, TEAM_NAME_LIMIT, type TeamBody } from './api'

const props = defineProps<{
  supportDeskKey: string
  initial: TeamBody
  saving: boolean
  error: Error | null
}>()
const emit = defineEmits<{ save: [body: TeamBody]; cancel: [] }>()

const { t } = useI18n()
const id = useId()
const staff = useStaff()
const supportDesk = useSupportDesk(() => props.supportDeskKey)
const departments = useDepartments()
const members = computed(() => {
  const department = departments.data.value?.find(
    (candidate) => candidate.id === supportDesk.data.value?.departmentId,
  )
  return (staff.data.value ?? []).filter((person) =>
    department?.members.some((member) => member.id === person.id),
  )
})
const name = ref(props.initial.name)
const memberIds = ref<string[]>([...props.initial.memberIds])
const assignment = ref(props.initial.assignment)
const requestTypeIds = ref<string[]>([...props.initial.requestTypeIds])
const requestTypes = useRequestTypes(() => props.supportDeskKey)

function save() {
  if (name.value.trim() === '') return
  emit('save', {
    name: name.value,
    memberIds: memberIds.value,
    assignment: assignment.value,
    requestTypeIds: requestTypeIds.value,
  })
}
</script>

<template>
  <form class="space-y-3" @submit.prevent="save">
    <div class="space-y-1.5">
      <label :for="`${id}-name`" class="block text-sm font-medium">{{ t('team.name') }}</label>
      <input
        :id="`${id}-name`"
        v-model="name"
        required
        :maxlength="TEAM_NAME_LIMIT"
        :class="inputClass"
      />
    </div>
    <fieldset class="space-y-1.5">
      <legend class="text-sm font-medium">{{ t('team.members') }}</legend>
      <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('team.membersHint') }}</p>
      <div class="grid gap-1 sm:grid-cols-2">
        <label v-for="person in members" :key="person.id" class="flex items-center gap-2 text-sm">
          <input v-model="memberIds" type="checkbox" :value="person.id" />
          {{ person.displayName }}
        </label>
      </div>
    </fieldset>
    <div class="space-y-1.5">
      <label :for="`${id}-assignment`" class="block text-sm font-medium">
        {{ t('team.assignment') }}
      </label>
      <select :id="`${id}-assignment`" v-model="assignment" :class="inputClass">
        <option v-for="method in assignmentMethods" :key="method" :value="method">
          {{ t(`team.assignments.${method}`) }}
        </option>
      </select>
      <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('team.assignmentHint') }}</p>
    </div>
    <fieldset class="space-y-1.5">
      <legend class="text-sm font-medium">{{ t('team.requestTypes') }}</legend>
      <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('team.requestTypesHint') }}</p>
      <div class="grid gap-1 sm:grid-cols-2">
        <label
          v-for="type in requestTypes.data.value"
          :key="type.id"
          class="flex items-center gap-2 text-sm"
        >
          <input v-model="requestTypeIds" type="checkbox" :value="type.id" />
          {{ type.name }}
        </label>
      </div>
    </fieldset>
    <p v-if="error" role="alert" class="text-sm text-red-600">
      {{
        error instanceof HttpError && error.status === 409 ? t('team.duplicate') : t('team.failed')
      }}
    </p>
    <div class="flex justify-end gap-2">
      <button type="button" :class="secondaryButtonClass" @click="emit('cancel')">
        {{ t('team.cancel') }}
      </button>
      <button type="submit" :class="primaryButtonClass" :disabled="saving">
        {{ saving ? t('team.saving') : t('team.save') }}
      </button>
    </div>
  </form>
</template>
