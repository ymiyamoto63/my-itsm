<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCustomerScopes, type CustomerScope } from '@/features/platform/it-service'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import { useDeleteAsset, useSaveAsset, type Asset, type AssetType } from './api'
import { assetDraftFrom, assetInputFrom, emptyAssetDraft } from './asset-draft'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

const props = defineProps<{ asset: Asset | null; types: AssetType[] }>()
const emit = defineEmits<{ saved: [asset: Asset]; deleted: [] }>()

const { t } = useI18n()
const save = useSaveAsset()
const scopes = useCustomerScopes()
const deleteAsset = useDeleteAsset()

const draft = ref(emptyAssetDraft(props.types))
watch(
  () => props.asset,
  (asset) => {
    draft.value = asset === null ? emptyAssetDraft(props.types) : assetDraftFrom(asset)
  },
  { immediate: true },
)

const customerChoices = computed(() => {
  let company = ''
  return (scopes.data.value ?? []).map((scope: CustomerScope) => {
    if (scope.kind === 'COMPANY') company = scope.name
    return {
      value: `${scope.kind}:${scope.id}`,
      label:
        scope.kind === 'COMPANY'
          ? t('asset.wholeCompany', { name: scope.name })
          : `${company} / ${scope.name}`,
    }
  })
})

const customer = computed({
  get: () =>
    draft.value.customer === null ? '' : `${draft.value.customer.kind}:${draft.value.customer.id}`,
  set: (value: string) => {
    const [kind, id] = value.split(':')
    draft.value.customer =
      (kind === 'COMPANY' || kind === 'ORGANIZATION') && id !== undefined ? { kind, id } : null
  },
})

const type = computed(() => props.types.find((candidate) => candidate.id === draft.value.typeId))
const error = computed(() => {
  const failure = save.error.value ?? deleteAsset.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.status === 409
    ? t('asset.nameTaken')
    : failure instanceof HttpError && failure.status === 400
      ? t('asset.invalid')
      : t('asset.failed')
})

function submit() {
  save.mutate(
    { id: props.asset?.id ?? null, input: assetInputFrom(draft.value, type.value) },
    {
      onSuccess: (saved) => {
        emit('saved', saved)
      },
    },
  )
}

async function removeAsset() {
  const asset = props.asset
  if (asset === null) return
  const confirmed = await confirmAction({
    message: t('asset.deleteConfirm', { name: asset.name }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deleteAsset.mutate(asset.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: asset.name }))
      emit('deleted')
    },
  })
}
</script>

<template>
  <form
    :class="[cardClass, 'space-y-4 p-5']"
    :aria-label="asset === null ? t('asset.new') : asset.name"
    @submit.prevent="submit"
  >
    <h2 class="text-base font-semibold">{{ asset === null ? t('asset.new') : asset.name }}</h2>
    <div class="grid gap-4 sm:grid-cols-2">
      <div class="space-y-1.5">
        <label for="asset-type" class="block text-sm font-medium">{{ t('asset.type') }}</label>
        <select id="asset-type" v-model="draft.typeId" :class="inputClass" required>
          <option v-for="option in types" :key="option.id" :value="option.id">
            {{ option.name }}
          </option>
        </select>
      </div>
      <div class="space-y-1.5">
        <label for="asset-name" class="block text-sm font-medium">{{ t('asset.name') }}</label>
        <input id="asset-name" v-model="draft.name" :class="inputClass" required maxlength="100" />
      </div>
      <div class="space-y-1.5 sm:col-span-2">
        <label for="asset-customer" class="block text-sm font-medium">
          {{ t('asset.customer') }}
        </label>
        <select id="asset-customer" v-model="customer" :class="inputClass">
          <option value="">{{ t('asset.ownCompany') }}</option>
          <option
            v-if="draft.customer !== null && !customerChoices.some((c) => c.value === customer)"
            :value="customer"
          >
            {{ asset?.customer?.name ?? '' }}
          </option>
          <option v-for="choice in customerChoices" :key="choice.value" :value="choice.value">
            {{ choice.label }}
          </option>
        </select>
        <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('asset.customerHint') }}</p>
      </div>
      <div class="space-y-1.5 sm:col-span-2">
        <label for="asset-owner" class="block text-sm font-medium">{{ t('asset.owner') }}</label>
        <input
          id="asset-owner"
          v-model="draft.owner"
          type="email"
          :placeholder="t('asset.ownerPlaceholder')"
          :class="inputClass"
        />
        <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('asset.ownerHint') }}</p>
      </div>
      <div v-for="attribute in type?.attributes ?? []" :key="attribute" class="space-y-1.5">
        <label :for="`asset-attribute-${attribute}`" class="block text-sm font-medium">
          {{ attribute }}
        </label>
        <input
          :id="`asset-attribute-${attribute}`"
          v-model="draft.values[attribute]"
          maxlength="200"
          :class="inputClass"
        />
      </div>
    </div>
    <p v-if="error" role="alert" class="text-sm text-red-600 dark:text-red-400">{{ error }}</p>
    <div class="flex items-center gap-2">
      <button
        type="submit"
        :class="primaryButtonClass"
        :disabled="draft.name.trim() === '' || draft.typeId === '' || save.isPending.value"
      >
        {{ asset === null ? t('asset.create') : t('asset.save') }}
      </button>
      <button
        v-if="asset !== null"
        type="button"
        :class="[secondaryButtonClass, 'ml-auto text-red-600']"
        :disabled="deleteAsset.isPending.value"
        @click="removeAsset"
      >
        {{ t('asset.delete') }}
      </button>
      <p v-if="save.isSuccess.value" role="status" class="text-sm text-emerald-700">
        {{ t('asset.saved') }}
      </p>
    </div>
  </form>
</template>
