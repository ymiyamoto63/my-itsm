<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCurrentUser } from '@/features/platform/auth'
import { TeamEditor } from '@/features/platform/team'
import { HttpError } from '@/shared/api/http'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import {
  bodyOf,
  canManage,
  canReadDocuments,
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
import PortalLink from './PortalLink.vue'
import AppPage from '@/shared/ui/AppPage.vue'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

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
  const user = currentUser.data.value
  return user !== null && user !== undefined && canManage(department, user)
}

function readsDocuments(department: Department) {
  const user = currentUser.data.value
  return user !== null && user !== undefined && canReadDocuments(department, user)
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

async function removeDepartment(department: Department) {
  const confirmed = await confirmAction({
    message: t('department.deleteConfirm', { name: department.name }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deletion.mutate(department.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: department.name }))
    },
  })
}
</script>

<template>
  <AppPage :title="t('department.title')" :lead="t('department.lead')">
    <div class="mt-6 space-y-4">
      <p v-if="deletion.error.value" role="alert" class="text-sm text-danger">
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
              :initial="{ name: '', portalUrl: null, members: [] }"
              renamable
              :administers-system="false"
              :saving="create.isPending.value"
              :error="create.error.value"
              @save="add"
              @cancel="adding = false"
            />
          </div>
          <button
            v-else-if="isAdmin"
            type="button"
            :class="primaryButtonClass"
            @click="startAdding"
          >
            {{ t('department.add') }}
          </button>
          <EmptyState
            v-if="departments.data.value.length === 0 && !adding"
            class="mt-6"
            :message="t('department.empty')"
          />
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
                  <p v-if="department.portalUrl" class="mt-1">
                    <PortalLink
                      :url="department.portalUrl"
                      :label="t('department.portal.openLabel', { name: department.name })"
                    />
                  </p>
                  <p v-if="department.members.length === 0" class="mt-1 text-sm text-secondary">
                    {{ t('department.noMembers') }}
                  </p>
                  <p
                    v-for="line in membersByRole(department)"
                    :key="line"
                    class="mt-1 text-sm text-secondary"
                  >
                    {{ line }}
                  </p>
                  <p v-if="readsDocuments(department)" class="mt-2">
                    <RouterLink
                      :to="{
                        name: 'department-documents',
                        params: { departmentId: department.id },
                      }"
                      class="text-sm text-primary-strong underline"
                      :aria-label="t('department.documents.openLabel', { name: department.name })"
                      >{{ t('department.documents.open') }}</RouterLink
                    >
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
              <template v-if="canEdit(department) && editing !== department.id">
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
    </div>
  </AppPage>
</template>
