<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import AppPage from '@/shared/ui/AppPage.vue'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import { confirmAction } from '@/shared/ui/confirm'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  VENDOR_CONTACT_LIMIT,
  VENDOR_NAME_LIMIT,
  useAddVendor,
  useChangeVendor,
  useRemoveVendor,
  useVendors,
  type Vendor,
} from './api'

const { t } = useI18n()
const vendors = useVendors()
const add = useAddVendor()
const change = useChangeVendor()
const removal = useRemoveVendor()

const name = ref('')
const contact = ref('')
const editing = ref<string | null>(null)
const editName = ref('')
const editContact = ref('')

const failure = computed(() => {
  const error = add.error.value ?? change.error.value ?? removal.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('vendor.failed')
})

function reset() {
  add.reset()
  change.reset()
  removal.reset()
}

function addVendor() {
  reset()
  add.mutate(
    { name: name.value, contact: contact.value },
    {
      onSuccess: () => {
        name.value = ''
        contact.value = ''
      },
    },
  )
}

function startEditing(vendor: Vendor) {
  reset()
  editing.value = vendor.id
  editName.value = vendor.name
  editContact.value = vendor.contact
}

function saveEditing(id: string) {
  reset()
  change.mutate(
    { id, name: editName.value, contact: editContact.value },
    { onSuccess: () => (editing.value = null) },
  )
}

async function removeVendor(vendor: Vendor) {
  const confirmed = await confirmAction({
    message: t('vendor.removeConfirm', { name: vendor.name }),
    action: t('vendor.remove'),
    destructive: true,
  })
  if (!confirmed) return
  reset()
  removal.mutate(vendor.id)
}
</script>

<template>
  <AppPage :title="t('vendor.title')" :lead="t('vendor.lead')">
    <div class="mt-6 space-y-6">
      <section :class="[cardClass, 'space-y-4 p-5']" aria-labelledby="vendor-add-title">
        <h2 id="vendor-add-title" class="text-base font-semibold">{{ t('vendor.add') }}</h2>
        <form class="space-y-4" @submit.prevent="addVendor">
          <div class="space-y-1.5">
            <label for="vendor-name" class="block text-sm font-medium">{{
              t('vendor.name')
            }}</label>
            <input
              id="vendor-name"
              v-model="name"
              required
              :maxlength="VENDOR_NAME_LIMIT"
              :class="inputClass"
            />
          </div>
          <div class="space-y-1.5">
            <label for="vendor-contact" class="block text-sm font-medium">
              {{ t('vendor.contact') }}
            </label>
            <input
              id="vendor-contact"
              v-model="contact"
              :maxlength="VENDOR_CONTACT_LIMIT"
              :class="inputClass"
            />
            <p class="text-xs text-muted">{{ t('vendor.contactHint') }}</p>
          </div>
          <button type="submit" :class="primaryButtonClass" :disabled="add.isPending.value">
            {{ t('vendor.add') }}
          </button>
        </form>
      </section>

      <section :class="[cardClass, 'space-y-4 p-5']" aria-labelledby="vendor-list-title">
        <h2 id="vendor-list-title" class="text-base font-semibold">{{ t('vendor.title') }}</h2>
        <p v-if="failure" role="alert" class="text-sm text-danger">{{ failure }}</p>
        <QueryState :queries="[vendors]">
          <EmptyState v-if="vendors.data.value?.length === 0" :message="t('vendor.none')" />
          <ul v-else class="divide-y divide-line">
            <li v-for="vendor in vendors.data.value" :key="vendor.id" class="py-3">
              <form
                v-if="editing === vendor.id"
                class="space-y-3"
                @submit.prevent="saveEditing(vendor.id)"
              >
                <label :for="`vendor-name-${vendor.id}`" class="sr-only">{{
                  t('vendor.name')
                }}</label>
                <input
                  :id="`vendor-name-${vendor.id}`"
                  v-model="editName"
                  required
                  :maxlength="VENDOR_NAME_LIMIT"
                  :class="inputClass"
                />
                <label :for="`vendor-contact-${vendor.id}`" class="sr-only">
                  {{ t('vendor.contact') }}
                </label>
                <input
                  :id="`vendor-contact-${vendor.id}`"
                  v-model="editContact"
                  :maxlength="VENDOR_CONTACT_LIMIT"
                  :class="inputClass"
                />
                <div class="flex gap-2">
                  <button
                    type="submit"
                    :class="secondaryButtonClass"
                    :disabled="change.isPending.value"
                  >
                    {{ t('vendor.save') }}
                  </button>
                  <button type="button" :class="quietButtonClass" @click="editing = null">
                    {{ t('vendor.cancel') }}
                  </button>
                </div>
              </form>
              <div v-else class="flex flex-wrap items-center justify-between gap-2">
                <div class="min-w-0">
                  <p class="text-sm font-medium wrap-anywhere">{{ vendor.name }}</p>
                  <p v-if="vendor.contact !== ''" class="text-xs wrap-anywhere text-muted">
                    {{ vendor.contact }}
                  </p>
                </div>
                <div class="flex gap-2">
                  <button type="button" :class="quietButtonClass" @click="startEditing(vendor)">
                    {{ t('vendor.edit') }}
                  </button>
                  <button
                    type="button"
                    :class="quietButtonClass"
                    :disabled="removal.isPending.value"
                    @click="removeVendor(vendor)"
                  >
                    {{ t('vendor.remove') }}
                  </button>
                </div>
              </div>
            </li>
          </ul>
        </QueryState>
      </section>
    </div>
  </AppPage>
</template>
