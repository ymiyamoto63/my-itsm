<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { formatDateTime } from '@/features/request'
import { HttpError } from '@/shared/api/http'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import {
  useChangeTenantStatus,
  useCreateTenant,
  useDeleteTenant,
  useInviteAdministrator,
  useTenants,
  type Tenant,
} from './api'

const { t } = useI18n()
const tenants = useTenants()
const create = useCreateTenant()
const invite = useInviteAdministrator()
const changeStatus = useChangeTenantStatus()

const tenantName = ref('')
const slug = ref('')
const email = ref('')
const name = ref('')
const created = ref<{ slug: string; email: string } | null>(null)
const usageKeys = ['administrators', 'agents', 'customers', 'requests', 'recentRequests'] as const

const createError = computed(() => problemOf(create.error.value, t('operator.tenants.slugTaken')))
const canCreate = computed(
  () =>
    tenantName.value.trim() !== '' &&
    /^[a-z0-9]([a-z0-9-]{0,30}[a-z0-9])?$/.test(slug.value) &&
    email.value.trim() !== '' &&
    name.value.trim() !== '' &&
    !create.isPending.value,
)

function problemOf(error: Error | null, conflict: string): string | null {
  if (error === null) return null
  if (error instanceof HttpError && error.status === 409) return conflict
  if (error instanceof HttpError && error.detail !== undefined) return error.detail
  return t('common.saveFailed')
}

function submit() {
  created.value = null
  const administrator = { email: email.value.trim(), displayName: name.value.trim() }
  create.mutate(
    { name: tenantName.value.trim(), slug: slug.value, administrator },
    {
      onSuccess: (tenant) => {
        created.value = { slug: tenant.slug, email: administrator.email }
        tenantName.value = ''
        slug.value = ''
        email.value = ''
        name.value = ''
      },
    },
  )
}

const inviting = ref<string | null>(null)
const inviteEmail = ref('')
const inviteName = ref('')
const invited = ref<string | null>(null)
const inviteError = computed(() =>
  problemOf(invite.error.value, t('operator.tenants.inviteRefused')),
)

function startInvite(tenant: Tenant) {
  inviting.value = tenant.id
  inviteEmail.value = ''
  inviteName.value = ''
  invited.value = null
  invite.reset()
}

function sendInvite(tenant: Tenant) {
  const administrator = { email: inviteEmail.value.trim(), displayName: inviteName.value.trim() }
  invite.mutate(
    { tenant: tenant.id, administrator },
    {
      onSuccess: () => {
        invited.value = administrator.email
        inviting.value = null
      },
    },
  )
}

const deleteTenant = useDeleteTenant()
const deleting = ref<string | null>(null)
const deleteSlug = ref('')
const deleted = ref<string | null>(null)
const deleteError = computed(() =>
  deleteTenant.error.value === null ? null : t('common.saveFailed'),
)

function startDelete(tenant: Tenant) {
  deleting.value = tenant.id
  deleteSlug.value = ''
  deleted.value = null
  deleteTenant.reset()
}

function confirmDelete(tenant: Tenant) {
  deleteTenant.mutate(
    { tenant: tenant.id, slug: deleteSlug.value },
    {
      onSuccess: () => {
        deleted.value = tenant.slug
        deleting.value = null
      },
    },
  )
}

function statusAction(tenant: Tenant): string {
  return tenant.status === 'ACTIVE' ? t('operator.tenants.suspend') : t('operator.tenants.resume')
}

function toggleStatus(tenant: Tenant) {
  if (tenant.status === 'ACTIVE') {
    if (!window.confirm(t('operator.tenants.suspendConfirm', { slug: tenant.slug }))) return
    changeStatus.mutate({ tenant: tenant.id, status: 'SUSPENDED' })
  } else {
    changeStatus.mutate({ tenant: tenant.id, status: 'ACTIVE' })
  }
}
</script>

<template>
  <div class="mx-auto max-w-5xl space-y-8 px-4 py-8">
    <div>
      <h1 class="text-xl font-bold">{{ t('operator.tenants.title') }}</h1>
      <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
        {{ t('operator.tenants.lead') }}
      </p>
    </div>

    <section :class="[cardClass, 'space-y-4 p-5']" :aria-label="t('operator.tenants.createTitle')">
      <h2 class="text-base font-semibold">{{ t('operator.tenants.createTitle') }}</h2>
      <form class="grid gap-4 md:grid-cols-2" @submit.prevent="submit">
        <div class="space-y-1.5">
          <label for="tenant-name" class="block text-sm font-medium">
            {{ t('operator.tenants.name') }}
          </label>
          <input
            id="tenant-name"
            v-model="tenantName"
            maxlength="100"
            autocomplete="off"
            :class="inputClass"
          />
          <p class="text-xs text-slate-500 dark:text-slate-400">
            {{ t('operator.tenants.nameHint') }}
          </p>
        </div>
        <div class="space-y-1.5">
          <label for="tenant-slug" class="block text-sm font-medium">
            {{ t('operator.tenants.slug') }}
          </label>
          <input
            id="tenant-slug"
            v-model="slug"
            maxlength="32"
            autocomplete="off"
            :class="inputClass"
          />
          <p class="text-xs text-slate-500 dark:text-slate-400">
            {{ t('operator.tenants.slugHint') }}
          </p>
        </div>
        <div class="space-y-1.5">
          <label for="tenant-admin-email" class="block text-sm font-medium">
            {{ t('operator.tenants.administratorEmail') }}
          </label>
          <input
            id="tenant-admin-email"
            v-model="email"
            type="email"
            autocomplete="off"
            :class="inputClass"
          />
        </div>
        <div class="space-y-1.5">
          <label for="tenant-admin-name" class="block text-sm font-medium">
            {{ t('operator.tenants.administratorName') }}
          </label>
          <input
            id="tenant-admin-name"
            v-model="name"
            maxlength="100"
            autocomplete="off"
            :class="inputClass"
          />
        </div>
        <div class="md:col-span-2">
          <button type="submit" :class="primaryButtonClass" :disabled="!canCreate">
            {{ t('operator.tenants.create') }}
          </button>
        </div>
      </form>
      <p v-if="createError" role="alert" class="text-sm text-red-600 dark:text-red-400">
        {{ createError }}
      </p>
      <p
        v-if="created"
        role="status"
        class="rounded-lg bg-brand-50 p-3 text-sm dark:bg-brand-500/10"
      >
        {{ t('operator.tenants.created', created) }}
      </p>
    </section>

    <QueryState :queries="[tenants]">
      <p v-if="tenants.data.value?.length === 0" class="text-sm text-slate-500 dark:text-slate-400">
        {{ t('operator.tenants.none') }}
      </p>
      <p
        v-if="invited"
        role="status"
        class="rounded-lg bg-brand-50 p-3 text-sm dark:bg-brand-500/10"
      >
        {{ t('operator.tenants.invited', { email: invited }) }}
      </p>
      <p
        v-if="deleted"
        role="status"
        class="rounded-lg bg-brand-50 p-3 text-sm dark:bg-brand-500/10"
      >
        {{ t('operator.tenants.deleted', { slug: deleted }) }}
      </p>
      <ul class="space-y-3" :aria-label="t('operator.tenants.title')">
        <li
          v-for="tenant in tenants.data.value"
          :key="tenant.id"
          :class="[cardClass, 'space-y-4 p-5']"
        >
          <div class="flex flex-wrap items-start justify-between gap-3">
            <div class="min-w-0">
              <p class="flex flex-wrap items-center gap-2">
                <span class="truncate text-base font-semibold">{{ tenant.name }}</span>
                <span class="truncate font-mono text-sm text-slate-500 dark:text-slate-400">{{
                  tenant.slug
                }}</span>
                <span
                  class="rounded-full px-2 py-0.5 text-xs font-medium"
                  :class="
                    tenant.status === 'ACTIVE'
                      ? 'bg-emerald-50 text-emerald-700 dark:bg-emerald-500/10 dark:text-emerald-300'
                      : 'bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300'
                  "
                >
                  {{ t(`operator.tenants.status.${tenant.status}`) }}
                </span>
              </p>
              <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
                {{ t('operator.tenants.createdAt', { date: formatDateTime(tenant.createdAt) }) }}
              </p>
            </div>
            <div class="flex flex-wrap gap-2">
              <button
                type="button"
                :class="secondaryButtonClass"
                :aria-label="`${t('operator.tenants.invite')}: ${tenant.slug}`"
                @click="startInvite(tenant)"
              >
                {{ t('operator.tenants.invite') }}
              </button>
              <button
                type="button"
                :class="quietButtonClass"
                :aria-label="`${statusAction(tenant)}: ${tenant.slug}`"
                :disabled="changeStatus.isPending.value"
                @click="toggleStatus(tenant)"
              >
                {{ statusAction(tenant) }}
              </button>
              <button
                v-if="tenant.status === 'SUSPENDED'"
                type="button"
                :class="quietButtonClass"
                :aria-label="`${t('operator.tenants.delete')}: ${tenant.slug}`"
                @click="startDelete(tenant)"
              >
                {{ t('operator.tenants.delete') }}
              </button>
            </div>
          </div>
          <dl class="grid grid-cols-2 gap-3 sm:grid-cols-5">
            <div v-for="key in usageKeys" :key="key">
              <dt class="text-xs text-slate-500 dark:text-slate-400">
                {{ t(`operator.tenants.usage.${key}`) }}
              </dt>
              <dd class="text-lg font-semibold tabular-nums">{{ tenant.usage[key] }}</dd>
            </div>
          </dl>
          <form
            v-if="inviting === tenant.id"
            class="grid gap-3 border-t border-slate-200 pt-4 sm:grid-cols-[1fr_1fr_auto] sm:items-end dark:border-slate-800"
            :aria-label="t('operator.tenants.inviteTitle', { slug: tenant.slug })"
            @submit.prevent="sendInvite(tenant)"
          >
            <div class="space-y-1.5">
              <label :for="`invite-email-${tenant.id}`" class="block text-sm font-medium">
                {{ t('operator.tenants.administratorEmail') }}
              </label>
              <input
                :id="`invite-email-${tenant.id}`"
                v-model="inviteEmail"
                type="email"
                autocomplete="off"
                :class="inputClass"
              />
            </div>
            <div class="space-y-1.5">
              <label :for="`invite-name-${tenant.id}`" class="block text-sm font-medium">
                {{ t('operator.tenants.administratorName') }}
              </label>
              <input
                :id="`invite-name-${tenant.id}`"
                v-model="inviteName"
                maxlength="100"
                autocomplete="off"
                :class="inputClass"
              />
            </div>
            <div class="flex gap-2">
              <button
                type="submit"
                :class="primaryButtonClass"
                :disabled="
                  inviteEmail.trim() === '' || inviteName.trim() === '' || invite.isPending.value
                "
              >
                {{ t('operator.tenants.send') }}
              </button>
              <button type="button" :class="quietButtonClass" @click="inviting = null">
                {{ t('operator.tenants.cancel') }}
              </button>
            </div>
            <p
              v-if="inviteError"
              role="alert"
              class="text-sm text-red-600 sm:col-span-3 dark:text-red-400"
            >
              {{ inviteError }}
            </p>
          </form>
          <form
            v-if="deleting === tenant.id"
            class="space-y-3 border-t border-slate-200 pt-4 dark:border-slate-800"
            :aria-label="t('operator.tenants.deleteTitle', { slug: tenant.slug })"
            @submit.prevent="confirmDelete(tenant)"
          >
            <p class="text-sm text-red-700 dark:text-red-300">
              {{ t('operator.tenants.deleteWarning') }}
            </p>
            <div class="flex flex-wrap items-end gap-2">
              <div class="min-w-0 flex-1 space-y-1.5">
                <label :for="`delete-slug-${tenant.id}`" class="block text-sm font-medium">
                  {{ t('operator.tenants.deleteConfirm') }}
                </label>
                <input
                  :id="`delete-slug-${tenant.id}`"
                  v-model="deleteSlug"
                  autocomplete="off"
                  :class="inputClass"
                />
              </div>
              <button
                type="submit"
                class="inline-flex items-center justify-center rounded-lg bg-red-600 px-3 py-2 text-sm font-semibold text-white shadow-xs transition hover:bg-red-700 disabled:cursor-not-allowed disabled:opacity-60"
                :disabled="deleteSlug !== tenant.slug || deleteTenant.isPending.value"
              >
                {{ t('operator.tenants.deleteNow') }}
              </button>
              <button type="button" :class="quietButtonClass" @click="deleting = null">
                {{ t('operator.tenants.cancel') }}
              </button>
            </div>
            <p v-if="deleteError" role="alert" class="text-sm text-red-600 dark:text-red-400">
              {{ deleteError }}
            </p>
          </form>
        </li>
      </ul>
    </QueryState>
  </div>
</template>
