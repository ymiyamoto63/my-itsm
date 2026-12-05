<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRequestTypes } from '@/features/platform/support-desk'
import { inputClass } from '@/shared/ui/classes'
import { usePlanSlas } from './plan-sla-api'
import { planScope, typeScope, type SlaScope } from './sla-scope'

const props = defineProps<{ supportDeskKey: string }>()
const scope = defineModel<SlaScope>({ required: true })

const { t } = useI18n()
const requestTypes = useRequestTypes(() => props.supportDeskKey)
const plans = usePlanSlas(() => props.supportDeskKey)
</script>

<template>
  <div class="max-w-sm space-y-1">
    <label for="sla-scope" class="block text-sm font-medium">{{
      t('supportDeskAdmin.sla.scope')
    }}</label>
    <select id="sla-scope" v-model="scope" :class="inputClass">
      <option value="">{{ t('supportDeskAdmin.sla.supportDeskScope') }}</option>
      <optgroup
        v-if="(requestTypes.data.value ?? []).length > 0"
        :label="t('supportDeskAdmin.sla.typeScopes')"
      >
        <option v-for="type in requestTypes.data.value" :key="type.id" :value="typeScope(type.id)">
          {{ type.name }}
        </option>
      </optgroup>
      <optgroup
        v-if="(plans.data.value ?? []).length > 0"
        :label="t('supportDeskAdmin.sla.planScopes')"
      >
        <option v-for="plan in plans.data.value" :key="plan.planId" :value="planScope(plan.planId)">
          {{
            t('supportDeskAdmin.sla.planOption', { service: plan.serviceName, plan: plan.planName })
          }}
        </option>
      </optgroup>
    </select>
  </div>
</template>
