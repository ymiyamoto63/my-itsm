<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import { useDeleteAssetType, useSaveAssetType, type AssetType } from './api'
import { assetTypeInputFrom } from './asset-draft'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

const props = defineProps<{ types: AssetType[] }>()

const { t } = useI18n()
const save = useSaveAssetType()
const deleteType = useDeleteAssetType()

const selectedId = ref<string | null>(null)
const name = ref('')
const lines = ref('')
const selected = computed(() => props.types.find((type) => type.id === selectedId.value))

watch(
  selected,
  (type) => {
    name.value = type?.name ?? ''
    lines.value = type?.attributes.join('\n') ?? ''
  },
  { immediate: true },
)

const error = computed(() => {
  const failure = save.error.value ?? deleteType.error.value
  if (failure === null) return null
  if (failure instanceof HttpError && failure.status === 409) {
    return deleteType.error.value === null ? t('asset.types.nameTaken') : t('asset.types.inUse')
  }
  return t('asset.types.failed')
})

function submit() {
  save.mutate(
    { id: selectedId.value, input: assetTypeInputFrom(name.value, lines.value) },
    {
      onSuccess: (type) => {
        selectedId.value = type.id
      },
    },
  )
}

async function removeType() {
  const type = selected.value
  if (type === undefined) return
  const confirmed = await confirmAction({
    message: t('asset.types.deleteConfirm', { name: type.name }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deleteType.mutate(type.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: type.name }))
      selectedId.value = null
    },
  })
}
</script>

<template>
  <section :class="[cardClass, 'space-y-4 p-5']" :aria-label="t('asset.types.title')">
    <div>
      <h2 class="text-base font-semibold">{{ t('asset.types.title') }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">{{ t('asset.types.lead') }}</p>
    </div>
    <div class="flex flex-wrap gap-2">
      <button
        v-for="type in types"
        :key="type.id"
        type="button"
        :class="[secondaryButtonClass, type.id === selectedId ? 'ring-2 ring-brand-500' : '']"
        @click="selectedId = type.id"
      >
        {{ type.name }}
      </button>
      <button type="button" :class="secondaryButtonClass" @click="selectedId = null">
        {{ t('asset.types.add') }}
      </button>
    </div>
    <form class="grid gap-4 sm:grid-cols-2" @submit.prevent="submit">
      <div class="space-y-1.5">
        <label for="asset-type-name" class="block text-sm font-medium">
          {{ t('asset.types.name') }}
        </label>
        <input id="asset-type-name" v-model="name" maxlength="60" required :class="inputClass" />
      </div>
      <div class="space-y-1.5">
        <label for="asset-type-attributes" class="block text-sm font-medium">
          {{ t('asset.types.attributes') }}
        </label>
        <textarea
          id="asset-type-attributes"
          v-model="lines"
          rows="4"
          :placeholder="t('asset.types.attributesPlaceholder')"
          :class="inputClass"
        />
      </div>
      <p v-if="error" role="alert" class="text-sm text-red-600 sm:col-span-2 dark:text-red-400">
        {{ error }}
      </p>
      <div class="flex gap-2 sm:col-span-2">
        <button
          type="submit"
          :class="primaryButtonClass"
          :disabled="name.trim() === '' || save.isPending.value"
        >
          {{ selected === undefined ? t('asset.types.create') : t('asset.types.save') }}
        </button>
        <button
          v-if="selected !== undefined"
          type="button"
          :class="[secondaryButtonClass, 'ml-auto text-red-600']"
          :disabled="deleteType.isPending.value"
          @click="removeType"
        >
          {{ t('asset.types.delete') }}
        </button>
      </div>
    </form>
  </section>
</template>
