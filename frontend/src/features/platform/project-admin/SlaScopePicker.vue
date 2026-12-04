<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRequestTypes } from '@/features/platform/project'
import { inputClass } from '@/shared/ui/classes'

const props = defineProps<{ projectKey: string }>()
const scope = defineModel<string | null>({ required: true })

const { t } = useI18n()
const requestTypes = useRequestTypes(() => props.projectKey)
</script>

<template>
  <div class="max-w-sm space-y-1">
    <label for="sla-scope" class="block text-sm font-medium">{{
      t('projectAdmin.sla.scope')
    }}</label>
    <select id="sla-scope" v-model="scope" :class="inputClass">
      <option :value="null">{{ t('projectAdmin.sla.projectScope') }}</option>
      <option v-for="type in requestTypes.data.value" :key="type.id" :value="type.id">
        {{ type.name }}
      </option>
    </select>
  </div>
</template>
