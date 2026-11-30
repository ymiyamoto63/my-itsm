<script setup lang="ts">
import { ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { useStaff } from '@/features/request'
import { HttpError } from '@/shared/api/http'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { TEAM_NAME_LIMIT, type TeamBody } from './api'

const props = defineProps<{ initial: TeamBody; saving: boolean; error: Error | null }>()
const emit = defineEmits<{ save: [body: TeamBody]; cancel: [] }>()

const { t } = useI18n()
const id = useId()
const staff = useStaff()
const name = ref(props.initial.name)
const memberIds = ref<string[]>([...props.initial.memberIds])

function save() {
  if (name.value.trim() === '') return
  emit('save', { name: name.value, memberIds: memberIds.value })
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
