<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { AssetCustomerPicker } from '@/features/configuration/asset'
import { useCurrentUser } from '@/features/platform/auth'
import { useItServices } from '@/features/platform/it-service'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { BODY_LIMIT, TITLE_LIMIT, tones, type AnnouncementBody } from './api'
import { fromLocalInput, toLocalInput } from './announcement-time'
import { useCustomerNames } from './customer-names'

const props = defineProps<{ initial: AnnouncementBody; saving: boolean; failed: boolean }>()
const emit = defineEmits<{ save: [body: AnnouncementBody]; cancel: [] }>()

const { t } = useI18n()
const itServices = useItServices()
const { data: me } = useCurrentUser()
const admin = computed(() => me.value?.role === 'ADMIN')
const manageable = computed(() =>
  (itServices.data.value ?? []).filter((itService) => itService.manageable),
)
const title = ref(props.initial.title)
const body = ref(props.initial.body)
const tone = ref(props.initial.tone)
const scope = ref(props.initial.itServiceKey ?? '')
watch(
  [manageable, admin],
  ([choices, isAdmin]) => {
    const first = choices[0]
    if (!isAdmin && scope.value === '' && first !== undefined) scope.value = first.key
  },
  { immediate: true },
)
const customerNames = useCustomerNames()
const customers = ref(props.initial.customers.map((customer) => customer.id))

function addCustomer(customer: { id: string }) {
  if (!customers.value.includes(customer.id)) customers.value = [...customers.value, customer.id]
}
const startsAt = ref(toLocalInput(props.initial.startsAt))
const endsAt = ref(props.initial.endsAt === null ? '' : toLocalInput(props.initial.endsAt))
const endsBeforeStart = computed(
  () => endsAt.value !== '' && startsAt.value !== '' && endsAt.value <= startsAt.value,
)
const canSave = computed(
  () => title.value.trim() !== '' && startsAt.value !== '' && !endsBeforeStart.value,
)

function submit() {
  if (!canSave.value) return
  emit('save', {
    itServiceKey: scope.value === '' ? null : scope.value,
    customers:
      scope.value === ''
        ? []
        : customerNames.choices.value
            .filter((choice) => customers.value.includes(choice.id))
            .map((choice) => ({ kind: choice.kind, id: choice.id })),
    title: title.value.trim(),
    body: body.value.trim(),
    tone: tone.value,
    startsAt: fromLocalInput(startsAt.value),
    endsAt: endsAt.value === '' ? null : fromLocalInput(endsAt.value),
  })
}
</script>

<template>
  <form class="space-y-3" @submit.prevent="submit">
    <div class="space-y-1">
      <label for="announcement-title" class="block text-xs font-medium">
        {{ t('announcement.fields.title') }}
      </label>
      <input id="announcement-title" v-model="title" :maxlength="TITLE_LIMIT" :class="inputClass" />
    </div>
    <div class="space-y-1">
      <label for="announcement-body" class="block text-xs font-medium">
        {{ t('announcement.fields.body') }}
      </label>
      <textarea
        id="announcement-body"
        v-model="body"
        rows="3"
        :maxlength="BODY_LIMIT"
        :class="inputClass"
      />
    </div>
    <div class="grid gap-3 sm:grid-cols-2">
      <div class="space-y-1">
        <label for="announcement-tone" class="block text-xs font-medium">
          {{ t('announcement.fields.tone') }}
        </label>
        <select id="announcement-tone" v-model="tone" :class="inputClass">
          <option v-for="value in tones" :key="value" :value="value">
            {{ t(`announcement.tones.${value}`) }}
          </option>
        </select>
      </div>
      <div class="space-y-1">
        <label for="announcement-scope" class="block text-xs font-medium">
          {{ t('announcement.fields.scope') }}
        </label>
        <select id="announcement-scope" v-model="scope" :class="inputClass">
          <option v-if="admin" value="">{{ t('announcement.everywhere') }}</option>
          <option v-for="itService in manageable" :key="itService.key" :value="itService.key">
            {{ itService.name }}
          </option>
        </select>
      </div>
      <div class="space-y-1">
        <label for="announcement-starts" class="block text-xs font-medium">
          {{ t('announcement.fields.startsAt') }}
        </label>
        <input
          id="announcement-starts"
          v-model="startsAt"
          type="datetime-local"
          :class="inputClass"
        />
      </div>
      <div class="space-y-1">
        <label for="announcement-ends" class="block text-xs font-medium">
          {{ t('announcement.fields.endsAt') }}
        </label>
        <input id="announcement-ends" v-model="endsAt" type="datetime-local" :class="inputClass" />
      </div>
    </div>
    <fieldset v-if="scope !== ''" class="space-y-2">
      <legend class="text-xs font-medium">{{ t('announcement.customers') }}</legend>
      <div class="max-h-48 space-y-1 overflow-y-auto">
        <label
          v-for="choice in customerNames.choices.value"
          :key="choice.id"
          class="flex items-center gap-2 text-sm"
        >
          <input v-model="customers" type="checkbox" :value="choice.id" />
          {{ choice.label }}
        </label>
      </div>
      <AssetCustomerPicker @pick="addCustomer" />
    </fieldset>
    <p v-if="tone === 'OUTAGE'" class="text-xs text-muted">
      {{ t('announcement.outageCounts') }}
    </p>
    <p v-if="endsBeforeStart" class="text-sm text-warning">
      {{ t('announcement.endsBeforeStart') }}
    </p>
    <p v-if="failed" role="alert" class="text-sm text-danger">
      {{ t('announcement.failed') }}
    </p>
    <div class="flex gap-2">
      <button type="submit" :class="primaryButtonClass" :disabled="saving || !canSave">
        {{ saving ? t('announcement.saving') : t('announcement.save') }}
      </button>
      <button type="button" :class="secondaryButtonClass" @click="emit('cancel')">
        {{ t('announcement.cancel') }}
      </button>
    </div>
  </form>
</template>
