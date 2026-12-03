<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { cardClass, inputClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useDeletePlace, usePlaces, useSavePlace, type Place, type PlaceKind } from './api'

const props = defineProps<{ kind: PlaceKind }>()

const { t } = useI18n()
const places = usePlaces(props.kind)
const save = useSavePlace(props.kind)
const deletePlace = useDeletePlace(props.kind)
const newName = ref('')

const errorOf = (error: Error | null) =>
  error === null
    ? null
    : error instanceof HttpError && error.detail !== undefined
      ? error.detail
      : t('serviceAccount.failed')

function add() {
  save.mutate(
    { id: null, name: newName.value.trim() },
    {
      onSuccess: () => {
        newName.value = ''
      },
    },
  )
}

function rename(place: Place) {
  const name = window.prompt(t('serviceAccount.renamePrompt'), place.name)?.trim()
  if (name !== undefined && name !== '' && name !== place.name) save.mutate({ id: place.id, name })
}

function removePlace(place: Place) {
  if (window.confirm(t('serviceAccount.deletePlaceConfirm', { name: place.name }))) {
    deletePlace.mutate(place.id)
  }
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']">
    <h2 class="font-semibold">{{ t(`serviceAccount.${kind}.title`) }}</h2>
    <form class="flex gap-2" @submit.prevent="add">
      <input
        v-model="newName"
        :aria-label="t(`serviceAccount.${kind}.name`)"
        :placeholder="t(`serviceAccount.${kind}.name`)"
        :class="inputClass"
      />
      <button
        type="submit"
        :class="[primaryButtonClass, 'shrink-0']"
        :disabled="newName.trim() === '' || save.isPending.value"
      >
        {{ t('serviceAccount.add') }}
      </button>
    </form>
    <p
      v-if="errorOf(save.error.value ?? deletePlace.error.value)"
      role="alert"
      class="text-sm text-red-600 dark:text-red-400"
    >
      {{ errorOf(save.error.value ?? deletePlace.error.value) }}
    </p>
    <QueryState :queries="[places]">
      <p v-if="places.data.value?.length === 0" class="text-sm text-slate-500 dark:text-slate-400">
        {{ t(`serviceAccount.${kind}.none`) }}
      </p>
      <ul v-else class="divide-y divide-slate-200 text-sm dark:divide-slate-800">
        <li
          v-for="place in places.data.value"
          :key="place.id"
          class="flex items-center justify-between gap-2 py-1.5"
        >
          <span class="min-w-0 break-words">{{ place.name }}</span>
          <span class="flex shrink-0 gap-1">
            <button
              type="button"
              :class="quietButtonClass"
              :aria-label="t('serviceAccount.renamePlace', { name: place.name })"
              @click="rename(place)"
            >
              {{ t('serviceAccount.rename') }}
            </button>
            <button
              type="button"
              :class="quietButtonClass"
              :aria-label="t('serviceAccount.deletePlace', { name: place.name })"
              :disabled="deletePlace.isPending.value"
              @click="removePlace(place)"
            >
              {{ t('common.delete') }}
            </button>
          </span>
        </li>
      </ul>
    </QueryState>
  </section>
</template>
