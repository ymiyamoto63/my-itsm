<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { handlersOf, useDepartments } from '@/features/platform/department'
import { useStaff } from '@/features/service-desk/request'
import {
  cardClass,
  inlineInputClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import { useDeleteOnCall, useSaveOnCall, type Rotation } from './api'
import {
  draftOf,
  MAX_MEMBERS,
  MAX_OVERRIDES,
  MAX_SHIFT_DAYS,
  moved,
  nextMorning,
  problemsOf,
} from './rotation-draft'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

const props = defineProps<{ departmentId: string; rotation: Rotation | null }>()

const { t } = useI18n()
const staff = useStaff()
const departments = useDepartments()
const handlers = computed(() => handlersOf(departments.data.value ?? [], props.departmentId))
const save = useSaveOnCall(() => props.departmentId)
const remove = useDeleteOnCall(() => props.departmentId)

const draft = ref(draftOf(props.rotation, nextMorning(new Date())))
const saved = ref(false)
const problems = computed(() => problemsOf(draft.value))
const presets = [
  { days: 1, label: 'daily' },
  { days: 7, label: 'weekly' },
  { days: 14, label: 'biweekly' },
] as const

const names = computed(
  () => new Map((staff.data.value ?? []).map((person) => [person.id, person.displayName])),
)
const candidates = computed(() =>
  handlers.value.filter((person) => !draft.value.memberIds.includes(person.id)),
)
const chosen = ref('')

function nameOf(id: string) {
  return (
    names.value.get(id) ??
    props.rotation?.members.find((member) => member.id === id)?.displayName ??
    ''
  )
}

function edited() {
  saved.value = false
}

function choosePreset(days: number) {
  draft.value.shiftDays = days
  edited()
}

function addMember() {
  if (chosen.value === '') return
  draft.value.memberIds = [...draft.value.memberIds, chosen.value]
  chosen.value = ''
  edited()
}

function move(index: number, offset: number) {
  draft.value.memberIds = moved(draft.value.memberIds, index, offset)
  edited()
}

function removeMember(index: number) {
  draft.value.memberIds = draft.value.memberIds.filter((_, at) => at !== index)
  edited()
}

function addOverride() {
  draft.value.overrides = [
    ...draft.value.overrides,
    { userId: '', startsAt: draft.value.firstHandoff, endsAt: '' },
  ]
  edited()
}

function removeOverride(index: number) {
  draft.value.overrides = draft.value.overrides.filter((_, at) => at !== index)
  edited()
}

function submit() {
  if (problems.value.length > 0) return
  save.mutate(draft.value, {
    onSuccess: (schedule) => {
      draft.value = draftOf(schedule.rotation, draft.value.firstHandoff)
      saved.value = true
    },
  })
}

async function deleteRotation() {
  const confirmed = await confirmAction({
    message: t('onCall.deleteConfirm'),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  remove.mutate(undefined, {
    onSuccess: () => {
      notify(t('onCall.deleted'))
      draft.value = draftOf(null, nextMorning(new Date()))
    },
  })
}
</script>

<template>
  <form
    :class="[cardClass, 'space-y-5 p-5']"
    :aria-label="t('onCall.editTitle')"
    novalidate
    @submit.prevent="submit"
    @input="edited"
  >
    <h2 class="text-sm font-semibold">{{ t('onCall.editTitle') }}</h2>

    <div class="grid gap-4 sm:grid-cols-2">
      <div class="space-y-1.5">
        <label for="on-call-handoff" class="block text-sm font-medium">
          {{ t('onCall.firstHandoff') }}
        </label>
        <input
          id="on-call-handoff"
          v-model="draft.firstHandoff"
          type="datetime-local"
          :class="inputClass"
        />
        <p class="text-xs text-muted">{{ t('onCall.firstHandoffHint') }}</p>
      </div>
      <div class="space-y-1.5">
        <label for="on-call-days" class="block text-sm font-medium">{{
          t('onCall.shiftDays')
        }}</label>
        <div class="flex items-center gap-2">
          <input
            id="on-call-days"
            v-model.number="draft.shiftDays"
            type="number"
            min="1"
            :max="MAX_SHIFT_DAYS"
            :class="[inlineInputClass, 'w-24']"
          />
          <span class="text-sm">{{ t('onCall.days') }}</span>
        </div>
        <div class="flex flex-wrap gap-1">
          <button
            v-for="preset in presets"
            :key="preset.days"
            type="button"
            :aria-pressed="draft.shiftDays === preset.days"
            :class="[
              'rounded-full border px-2.5 py-0.5 text-xs',
              draft.shiftDays === preset.days
                ? 'border-brand-400 bg-brand-50 text-brand-700 dark:bg-brand-500/15 dark:text-brand-100'
                : 'border-line text-secondary hover:bg-canvas',
            ]"
            @click="choosePreset(preset.days)"
          >
            {{ t(`onCall.presets.${preset.label}`) }}
          </button>
        </div>
      </div>
    </div>

    <div class="space-y-2">
      <h3 class="text-sm font-medium">{{ t('onCall.members') }}</h3>
      <ol :aria-label="t('onCall.members')" class="space-y-1">
        <li
          v-for="(id, index) in draft.memberIds"
          :key="id"
          class="flex items-center gap-2 rounded-lg border border-line px-3 py-1.5 text-sm"
        >
          <span class="w-5 text-right text-faint tabular-nums">{{ index + 1 }}</span>
          <span class="mr-auto font-medium">{{ nameOf(id) }}</span>
          <button
            type="button"
            :class="quietButtonClass"
            :disabled="index === 0"
            :aria-label="t('onCall.moveUp', { name: nameOf(id) })"
            @click="move(index, -1)"
          >
            ↑
          </button>
          <button
            type="button"
            :class="quietButtonClass"
            :disabled="index === draft.memberIds.length - 1"
            :aria-label="t('onCall.moveDown', { name: nameOf(id) })"
            @click="move(index, 1)"
          >
            ↓
          </button>
          <button
            type="button"
            :class="quietButtonClass"
            :aria-label="t('onCall.removeMember', { name: nameOf(id) })"
            @click="removeMember(index)"
          >
            ×
          </button>
        </li>
      </ol>
      <div v-if="draft.memberIds.length < MAX_MEMBERS" class="flex flex-wrap items-center gap-2">
        <select
          v-model="chosen"
          :aria-label="t('onCall.chooseMember')"
          :class="[inputClass, 'max-w-xs']"
        >
          <option value="" disabled>{{ t('onCall.chooseMember') }}</option>
          <option v-for="person in candidates" :key="person.id" :value="person.id">
            {{ person.displayName }}
          </option>
        </select>
        <button
          type="button"
          :class="secondaryButtonClass"
          :disabled="chosen === ''"
          @click="addMember"
        >
          {{ t('onCall.addMember') }}
        </button>
      </div>
    </div>

    <div class="space-y-2">
      <h3 class="text-sm font-medium">{{ t('onCall.overrides') }}</h3>
      <p class="text-xs text-muted">{{ t('onCall.overridesHint') }}</p>
      <ul :aria-label="t('onCall.overrides')" class="space-y-2">
        <li
          v-for="(override, index) in draft.overrides"
          :key="index"
          class="grid gap-2 rounded-lg border border-line p-3 sm:grid-cols-[1fr_1fr_1fr_auto] sm:items-end"
        >
          <label class="space-y-1 text-xs">
            <span class="block font-medium">{{ t('onCall.overrideUser') }}</span>
            <select v-model="override.userId" :class="inputClass">
              <option value="" disabled>{{ t('onCall.chooseMember') }}</option>
              <option v-for="person in handlers" :key="person.id" :value="person.id">
                {{ person.displayName }}
              </option>
            </select>
          </label>
          <label class="space-y-1 text-xs">
            <span class="block font-medium">{{ t('onCall.overrideFrom') }}</span>
            <input v-model="override.startsAt" type="datetime-local" :class="inputClass" />
          </label>
          <label class="space-y-1 text-xs">
            <span class="block font-medium">{{ t('onCall.overrideTo') }}</span>
            <input v-model="override.endsAt" type="datetime-local" :class="inputClass" />
          </label>
          <button
            type="button"
            :class="quietButtonClass"
            :aria-label="t('onCall.removeOverride')"
            @click="removeOverride(index)"
          >
            ×
          </button>
        </li>
      </ul>
      <button
        v-if="draft.overrides.length < MAX_OVERRIDES"
        type="button"
        :class="secondaryButtonClass"
        @click="addOverride"
      >
        {{ t('onCall.addOverride') }}
      </button>
    </div>

    <ul v-if="problems.length > 0" class="space-y-1 text-sm text-warning">
      <li v-for="problem in problems" :key="problem">{{ t(`onCall.problem.${problem}`) }}</li>
    </ul>

    <div class="flex flex-wrap items-center gap-3 border-t border-line pt-4">
      <button
        type="submit"
        :class="primaryButtonClass"
        :disabled="problems.length > 0 || save.isPending.value"
      >
        {{ t('onCall.save') }}
      </button>
      <p v-if="saved" role="status" class="text-sm text-success">
        {{ t('onCall.saved') }}
      </p>
      <p v-if="save.isError.value" role="alert" class="text-sm text-danger">
        {{ t('onCall.failed') }}
      </p>
      <button
        v-if="rotation"
        type="button"
        :class="[quietButtonClass, 'ml-auto text-danger']"
        :disabled="remove.isPending.value"
        @click="deleteRotation"
      >
        {{ t('onCall.delete') }}
      </button>
      <p v-if="remove.isError.value" role="alert" class="w-full text-sm text-danger">
        {{ t('common.deleteFailed') }}
      </p>
    </div>
  </form>
</template>
