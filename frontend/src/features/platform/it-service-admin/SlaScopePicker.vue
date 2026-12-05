<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRequestTypes } from '@/features/platform/it-service'
import { inputClass } from '@/shared/ui/classes'
import { usePlanSlas } from './plan-sla-api'
import { planScope, typeScope, type SlaScope } from './sla-scope'

const props = defineProps<{ itServiceKey: string }>()
const scope = defineModel<SlaScope>({ required: true })

const { t } = useI18n()
const requestTypes = useRequestTypes(() => props.itServiceKey)
const plans = usePlanSlas(() => props.itServiceKey)
</script>

<template>
  <div class="max-w-sm space-y-1">
    <label for="sla-scope" class="block text-sm font-medium">{{
      t('itServiceAdmin.sla.scope')
    }}</label>
    <select id="sla-scope" v-model="scope" :class="inputClass">
      <option value="">{{ t('itServiceAdmin.sla.itServiceScope') }}</option>
      <optgroup
        v-if="(requestTypes.data.value ?? []).length > 0"
        :label="t('itServiceAdmin.sla.typeScopes')"
      >
        <option v-for="type in requestTypes.data.value" :key="type.id" :value="typeScope(type.id)">
          {{ type.name }}
        </option>
      </optgroup>
      <optgroup
        v-if="(plans.data.value ?? []).length > 0"
        :label="t('itServiceAdmin.sla.planScopes')"
      >
        <option v-for="plan in plans.data.value" :key="plan.planId" :value="planScope(plan.planId)">
          {{
            t('itServiceAdmin.sla.planOption', { service: plan.serviceName, plan: plan.planName })
          }}
        </option>
      </optgroup>
    </select>
  </div>
</template>
