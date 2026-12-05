<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { SharingTarget } from '@/features/platform/support-desk'
import { useSharingName } from '@/features/service-desk/request'
import AppIcon from '@/shared/ui/AppIcon.vue'

defineProps<{
  targets: readonly SharingTarget[]
  name: string
  disabled?: boolean
}>()
const sharedWith = defineModel<string | null>({ required: true })

const { t } = useI18n()
const sharingName = useSharingName()

const optionClass = (selected: boolean) => [
  'relative flex cursor-pointer items-start gap-3 rounded-xl border p-3 transition has-[:focus-visible]:ring-3 has-[:focus-visible]:ring-brand-500/30 has-[:disabled]:cursor-not-allowed has-[:disabled]:opacity-60',
  selected
    ? 'border-brand-500 bg-brand-50 dark:border-brand-400 dark:bg-brand-500/10'
    : 'border-slate-200 hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800/50',
]
</script>

<template>
  <div class="grid gap-2 sm:grid-cols-2">
    <label
      v-for="target in targets"
      :key="target.id"
      :class="optionClass(sharedWith === target.id)"
    >
      <input
        v-model="sharedWith"
        type="radio"
        class="absolute inset-0 cursor-pointer opacity-0 disabled:cursor-not-allowed"
        :name="name"
        :value="target.id"
        :disabled="disabled"
      />
      <span
        class="mt-0.5 text-brand-600 dark:text-brand-300"
        :class="sharedWith === target.id ? '' : 'opacity-60'"
      >
        <AppIcon name="building" />
      </span>
      <span class="min-w-0">
        <span class="block text-sm font-medium break-words">
          {{ t('portal.shareWithOrganization', { name: sharingName(target) }) }}
        </span>
        <span class="block text-xs text-slate-500 dark:text-slate-400">
          {{
            target.kind === 'COMPANY'
              ? t('portal.shareWithCompanyHint', { name: target.name })
              : t('portal.shareWithOrganizationHint', { name: target.name })
          }}
        </span>
      </span>
    </label>
    <label :class="optionClass(sharedWith === null)">
      <input
        v-model="sharedWith"
        type="radio"
        class="absolute inset-0 cursor-pointer opacity-0 disabled:cursor-not-allowed"
        :name="name"
        :value="null"
        :disabled="disabled"
      />
      <span
        class="mt-0.5 text-slate-500 dark:text-slate-400"
        :class="sharedWith === null ? '' : 'opacity-60'"
      >
        <AppIcon name="lock" />
      </span>
      <span class="min-w-0">
        <span class="block text-sm font-medium">{{ t('portal.shareWithNobody') }}</span>
        <span class="block text-xs text-slate-500 dark:text-slate-400">
          {{ t('portal.shareWithNobodyHint') }}
        </span>
      </span>
    </label>
  </div>
</template>
