<script setup lang="ts">
import { ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { useStaff } from '@/features/service-desk/request'
import { HttpError } from '@/shared/api/http'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { DEPARTMENT_NAME_LIMIT, rolesOf, type DepartmentBody, type DepartmentRole } from './api'

const props = defineProps<{
  initial: DepartmentBody
  renamable: boolean
  administersSystem: boolean
  saving: boolean
  error: Error | null
}>()
const emit = defineEmits<{ save: [body: DepartmentBody]; cancel: [] }>()

const { t } = useI18n()
const id = useId()
const staff = useStaff()
const name = ref(props.initial.name)
const roles = ref<Record<string, DepartmentRole | ''>>(
  Object.fromEntries(props.initial.members.map((member) => [member.userId, member.role])),
)

function save() {
  if (name.value.trim() === '') return
  const members = Object.entries(roles.value).flatMap(([userId, role]) =>
    role === '' ? [] : [{ userId, role }],
  )
  emit('save', { name: name.value, members })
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
        :disabled="!renamable"
        :maxlength="DEPARTMENT_NAME_LIMIT"
        :class="inputClass"
      />
      <p v-if="!renamable" class="text-xs text-slate-500 dark:text-slate-400">
        {{ t('department.nameByAdmin') }}
      </p>
    </div>
    <fieldset class="space-y-1.5">
      <legend class="text-sm font-medium">{{ t('department.members') }}</legend>
      <p class="text-xs text-slate-500 dark:text-slate-400">
        {{ administersSystem ? t('department.systemHint') : t('department.membersHint') }}
      </p>
      <div class="grid gap-2 sm:grid-cols-2">
        <div
          v-for="person in staff.data.value"
          :key="person.id"
          class="flex items-center justify-between gap-2 text-sm"
        >
          <label :for="`${id}-${person.id}`" class="min-w-0 truncate">
            {{ person.displayName }}
          </label>
          <div class="w-40 shrink-0">
            <select
              :id="`${id}-${person.id}`"
              :value="roles[person.id] ?? ''"
              :class="inputClass"
              @change="
                roles[person.id] = ($event.target as HTMLSelectElement).value as DepartmentRole | ''
              "
            >
              <option value="">{{ t('department.notMember') }}</option>
              <option v-for="role in rolesOf({ administersSystem })" :key="role" :value="role">
                {{
                  administersSystem
                    ? t(`department.systemRoles.${role}`)
                    : t(`department.roles.${role}`)
                }}
              </option>
            </select>
          </div>
        </div>
      </div>
    </fieldset>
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
