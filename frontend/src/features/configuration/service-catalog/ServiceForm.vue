<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useSupportDesks } from '@/features/platform/support-desk'
import { useStaff } from '@/features/service-desk/request'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { DESCRIPTION_LIMIT, NAME_LIMIT, tiers, type ServiceBody } from './api'

const props = defineProps<{
  initial: ServiceBody
  owner?: { id: string; displayName: string } | null
  takenNames: string[]
  saving: boolean
  error: string | null
}>()
const emit = defineEmits<{ save: [body: ServiceBody]; cancel: [] }>()

const { t } = useI18n()
const name = ref(props.initial.name)
const description = ref(props.initial.description)
const tier = ref(props.initial.tier)
const ownerId = ref(props.initial.ownerId)
const supportDesk = ref(props.initial.supportDesk)
const supportDesks = useSupportDesks()
const staff = useStaff()
const owners = computed(() => {
  const people = staff.data.value ?? []
  const current = props.owner
  return current && !people.some((person) => person.id === current.id)
    ? [
        ...people,
        {
          id: current.id,
          displayName: t('serviceCatalog.formerOwner', { name: current.displayName }),
        },
      ]
    : people
})
const taken = computed(() => props.takenNames.includes(name.value.trim().toLowerCase()))
const canSave = computed(() => name.value.trim() !== '' && !taken.value)

function submit() {
  if (!canSave.value) return
  emit('save', {
    name: name.value.trim(),
    description: description.value.trim(),
    tier: tier.value,
    ownerId: ownerId.value,
    supportDesk: supportDesk.value,
  })
}
</script>

<template>
  <form class="space-y-3" @submit.prevent="submit">
    <div class="grid gap-3 sm:grid-cols-[minmax(0,1fr)_16rem]">
      <div class="space-y-1">
        <label for="service-name" class="block text-xs font-medium">
          {{ t('serviceCatalog.fields.name') }}
        </label>
        <input id="service-name" v-model="name" :maxlength="NAME_LIMIT" :class="inputClass" />
      </div>
      <div class="space-y-1">
        <label for="service-tier" class="block text-xs font-medium">
          {{ t('serviceCatalog.fields.tier') }}
        </label>
        <select id="service-tier" v-model="tier" :class="inputClass">
          <option v-for="value in tiers" :key="value" :value="value">
            {{ t(`serviceCatalog.tiers.${value}`) }}
          </option>
        </select>
      </div>
    </div>
    <div class="space-y-1">
      <label for="service-owner" class="block text-xs font-medium">
        {{ t('serviceCatalog.fields.owner') }}
      </label>
      <select id="service-owner" v-model="ownerId" :class="inputClass">
        <option :value="null">{{ t('serviceCatalog.noOwner') }}</option>
        <option v-for="person in owners" :key="person.id" :value="person.id">
          {{ person.displayName }}
        </option>
      </select>
    </div>
    <div class="space-y-1">
      <label for="service-support-desk" class="block text-xs font-medium">
        {{ t('serviceCatalog.fields.supportDesk') }}
      </label>
      <select id="service-support-desk" v-model="supportDesk" :class="inputClass">
        <option :value="null">{{ t('serviceCatalog.noSupportDesk') }}</option>
        <option v-for="desk in supportDesks.data.value" :key="desk.key" :value="desk.key">
          {{ desk.name }}
        </option>
      </select>
      <p class="text-xs text-slate-500 dark:text-slate-400">
        {{ t('serviceCatalog.supportDeskHint') }}
      </p>
    </div>
    <div class="space-y-1">
      <label for="service-description" class="block text-xs font-medium">
        {{ t('serviceCatalog.fields.description') }}
      </label>
      <textarea
        id="service-description"
        v-model="description"
        rows="2"
        :maxlength="DESCRIPTION_LIMIT"
        :class="inputClass"
      />
    </div>
    <p v-if="taken" class="text-sm text-amber-700 dark:text-amber-300">
      {{ t('serviceCatalog.nameTaken') }}
    </p>
    <p v-if="error" role="alert" class="text-sm text-red-600 dark:text-red-400">{{ error }}</p>
    <div class="flex gap-2">
      <button type="submit" :class="primaryButtonClass" :disabled="saving || !canSave">
        {{ saving ? t('serviceCatalog.saving') : t('serviceCatalog.save') }}
      </button>
      <button type="button" :class="secondaryButtonClass" @click="emit('cancel')">
        {{ t('serviceCatalog.cancel') }}
      </button>
    </div>
  </form>
</template>
