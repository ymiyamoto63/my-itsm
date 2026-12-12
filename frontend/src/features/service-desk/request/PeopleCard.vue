<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { inputClass, quietButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import SideCard from '@/shared/ui/SideCard.vue'
import { useAddPerson, usePeople, useRemovePerson, type RequestPerson } from './api'

const props = defineProps<{ requestKey: string; canManage: boolean; viewerId: string }>()
const emit = defineEmits<{ left: [] }>()

const { t } = useI18n()
const people = usePeople(() => props.requestKey)
const add = useAddPerson(() => props.requestKey)
const removal = useRemovePerson(() => props.requestKey)
const email = ref('')

function submit() {
  add.mutate(email.value.trim(), {
    onSuccess: () => {
      email.value = ''
    },
  })
}

function drop(person: RequestPerson) {
  removal.mutate(person, {
    onSuccess: () => {
      if (person.id === props.viewerId) {
        emit('left')
      }
    },
  })
}
</script>

<template>
  <SideCard
    v-if="people.data.value && (canManage || people.data.value.length > 0)"
    :title="t('request.people.title')"
    :lead="t('request.people.lead')"
    fold-id="people"
    :summary="t('common.count', { count: people.data.value.length })"
  >
    <ul v-if="people.data.value.length > 0" class="space-y-1">
      <li
        v-for="person in people.data.value"
        :key="person.id ?? person.name"
        class="flex items-center justify-between gap-2 text-sm"
      >
        <span class="min-w-0 truncate">
          {{ person.name }}
          <span v-if="!person.account" class="ml-1 text-xs text-muted">
            {{ t('request.people.mailOnly') }}
          </span>
        </span>
        <button
          v-if="canManage"
          type="button"
          :class="quietButtonClass"
          :aria-label="t('request.people.remove', { name: person.name })"
          :disabled="removal.isPending.value"
          @click="drop(person)"
        >
          ×
        </button>
        <button
          v-else-if="person.id === viewerId"
          type="button"
          :class="quietButtonClass"
          :disabled="removal.isPending.value"
          @click="drop(person)"
        >
          {{ t('request.people.leave') }}
        </button>
      </li>
    </ul>
    <p v-else class="text-sm text-muted">
      {{ t('request.people.none') }}
    </p>
    <form v-if="canManage" class="flex gap-2" @submit.prevent="submit">
      <input
        v-model="email"
        type="email"
        required
        :aria-label="t('request.people.email')"
        :placeholder="t('request.people.emailPlaceholder')"
        :class="[inputClass, 'min-w-0 flex-1']"
      />
      <button
        type="submit"
        :class="[secondaryButtonClass, 'shrink-0 whitespace-nowrap']"
        :disabled="add.isPending.value || email.trim() === ''"
      >
        {{ t('request.people.add') }}
      </button>
    </form>
    <p v-if="add.isError.value || removal.isError.value" role="alert" class="text-sm text-danger">
      {{ t('request.people.failed') }}
    </p>
  </SideCard>
</template>
