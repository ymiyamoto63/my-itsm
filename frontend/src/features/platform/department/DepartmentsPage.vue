<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCurrentUser } from '@/features/platform/auth'
import { TeamEditor } from '@/features/platform/team'
import { HttpError } from '@/shared/api/http'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  cardClass,
  emptyStateClass,
  primaryButtonClass,
  quietButtonClass,
} from '@/shared/ui/classes'
import {
  bodyOf,
  departmentRoles,
  membersOf,
  useChangeDepartment,
  useCreateDepartment,
  useDeleteDepartment,
  useDepartments,
  type Department,
  type DepartmentBody,
} from './api'
import BusinessCalendarEditor from './BusinessCalendarEditor.vue'
import DepartmentForm from './DepartmentForm.vue'

const { t } = useI18n()
const departments = useDepartments()
const create = useCreateDepartment()
const change = useChangeDepartment()
const deletion = useDeleteDepartment()
const currentUser = useCurrentUser()
const isAdmin = computed(() => currentUser.data.value?.role === 'ADMIN')
const adding = ref(false)
type Panel = 'calendar' | 'teams'
const showing = ref<{ department: string; panel: Panel } | null>(null)

function isShowing(department: Department, panel: Panel) {
  return showing.value?.department === department.id && showing.value.panel === panel
}

function toggle(department: Department, panel: Panel) {
  showing.value = isShowing(department, panel) ? null : { department: department.id, panel }
}

function canEdit(department: Department) {
  const me = currentUser.data.value?.id
  return (
    isAdmin.value || department.members.some((member) => member.id === me && member.role === 'LEAD')
  )
}

function membersByRole(department: Department) {
  return departmentRoles.flatMap((role) => {
    const names = department.members
      .filter((member) => member.role === role)
      .map((member) => member.displayName)
    return names.length === 0
      ? []
      : [
          t('department.roleMembers', {
            role: department.administersSystem
              ? t(`department.systemRoles.${role}`)
              : t(`department.roles.${role}`),
            names: names.join('、'),
          }),
        ]
  })
}
const editing = ref<string | null>(null)

function startAdding() {
  create.reset()
  editing.value = null
  adding.value = true
}

function startEditing(department: Department) {
  change.reset()
  adding.value = false
  editing.value = department.id
}

function add(body: DepartmentBody) {
  create.mutate(body, {
    onSuccess: () => {
      adding.value = false
    },
  })
}

function save(id: string, body: DepartmentBody) {
  change.mutate(
    { id, ...body },
    {
      onSuccess: () => {
        editing.value = null
      },
    },
  )
}

function removeDepartment(department: Department) {
  if (!window.confirm(t('department.deleteConfirm', { name: department.name }))) return
  deletion.mutate(department.id)
}
</script>

<template>
  <section class="mx-auto max-w-4xl space-y-4 px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('department.title') }}</h1>
    <p class="max-w-3xl text-sm text-slate-500 dark:text-slate-400">{{ t('department.lead') }}</p>
    <p v-if="deletion.error.value" role="alert" class="text-sm text-red-600">
      {{
        deletion.error.value instanceof HttpError && deletion.error.value.status === 409
          ? t('department.inUse')
          : t('department.failed')
      }}
    </p>
    <QueryState :queries="[departments]">
      <template v-if="departments.data.value">
        <div v-if="adding" :class="[cardClass, 'p-5']">
          <DepartmentForm
            :initial="{ name: '', members: [] }"
            renamable
            :administers-system="false"
            :saving="create.isPending.value"
            :error="create.error.value"
            @save="add"
            @cancel="adding = false"
          />
        </div>
        <button v-else-if="isAdmin" type="button" :class="primaryButtonClass" @click="startAdding">
          {{ t('department.add') }}
        </button>
        <p v-if="departments.data.value.length === 0 && !adding" :class="emptyStateClass">
          {{ t('department.empty') }}
        </p>
        <ul class="space-y-3">
          <li
            v-for="department in departments.data.value"
            :key="department.id"
            :class="[cardClass, 'p-5']"
          >
            <DepartmentForm
              v-if="editing === department.id"
              :initial="bodyOf(department)"
              :renamable="isAdmin"
              :administers-system="department.administersSystem"
              :saving="change.isPending.value"
              :error="change.error.value"
              @save="(body) => save(department.id, body)"
              @cancel="editing = null"
            />
            <div v-else class="flex items-start gap-3">
              <div class="min-w-0 flex-1">
                <h2 class="font-semibold">{{ department.name }}</h2>
                <p
                  v-if="department.members.length === 0"
                  class="mt-1 text-sm text-slate-600 dark:text-slate-300"
                >
                  {{ t('department.noMembers') }}
                </p>
                <p
                  v-for="line in membersByRole(department)"
                  :key="line"
                  class="mt-1 text-sm text-slate-600 dark:text-slate-300"
                >
                  {{ line }}
                </p>
              </div>
              <button
                v-if="canEdit(department)"
                type="button"
                :class="quietButtonClass"
                :aria-label="t('department.editLabel', { name: department.name })"
                @click="startEditing(department)"
              >
                {{ t('department.edit') }}
              </button>
              <button
                v-if="isAdmin && !department.administersSystem"
                type="button"
                :class="quietButtonClass"
                :aria-label="t('department.deleteLabel', { name: department.name })"
                @click="removeDepartment(department)"
              >
                {{ t('department.delete') }}
              </button>
            </div>
            <template v-if="isAdmin && editing !== department.id">
              <div class="mt-2 flex gap-3">
                <button
                  type="button"
                  :class="[quietButtonClass, 'px-0']"
                  :aria-expanded="isShowing(department, 'teams')"
                  @click="toggle(department, 'teams')"
                >
                  {{ t('team.title') }}
                </button>
                <button
                  type="button"
                  :class="[quietButtonClass, 'px-0']"
                  :aria-expanded="isShowing(department, 'calendar')"
                  @click="toggle(department, 'calendar')"
                >
                  {{ t('department.calendar.title') }}
                </button>
              </div>
              <div
                v-if="isShowing(department, 'teams')"
                class="mt-3"
                role="region"
                :aria-label="t('team.titleOf', { name: department.name })"
              >
                <TeamEditor
                  :department-id="department.id"
                  :members="membersOf(departments.data.value ?? [], department.id)"
                />
              </div>
              <div
                v-if="isShowing(department, 'calendar')"
                class="mt-3"
                role="region"
                :aria-label="t('department.calendar.titleOf', { name: department.name })"
              >
                <BusinessCalendarEditor :department-id="department.id" />
              </div>
            </template>
          </li>
        </ul>
      </template>
    </QueryState>
  </section>
</template>
