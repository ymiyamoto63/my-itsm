<script setup lang="ts">
import { computed, ref, useId, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useDigest, useSaveDigest, useStopDigest } from './api'

const { t } = useI18n()
const id = useId()
const digest = useDigest()
const saveDigest = useSaveDigest()
const stopDigest = useStopDigest()

const receive = ref(false)
const sendAt = ref('08:30')
const sla = ref(true)
const assigned = ref(true)
const teamUnassigned = ref(true)
const saved = ref(false)

watch(
  () => digest.data.value,
  (data) => {
    const setting = data?.setting
    receive.value = setting !== null && setting !== undefined
    if (setting) {
      sendAt.value = setting.sendAt.slice(0, 5)
      sla.value = setting.sla
      assigned.value = setting.assigned
      teamUnassigned.value = setting.teamUnassigned
    }
  },
  { immediate: true },
)

const noneChosen = computed(
  () => receive.value && !sla.value && !assigned.value && !teamUnassigned.value,
)
const failed = computed(() => saveDigest.isError.value || stopDigest.isError.value)
const pending = computed(() => saveDigest.isPending.value || stopDigest.isPending.value)

function save() {
  saved.value = false
  if (noneChosen.value) return
  const done = { onSuccess: () => (saved.value = true) }
  if (!receive.value) {
    stopDigest.mutate(undefined, done)
    return
  }
  saveDigest.mutate(
    {
      sendAt: sendAt.value,
      sla: sla.value,
      assigned: assigned.value,
      teamUnassigned: teamUnassigned.value,
    },
    done,
  )
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-labelledby="`${id}-title`">
    <div>
      <h2 :id="`${id}-title`" class="text-base font-semibold">{{ t('digest.title') }}</h2>
      <p class="mt-1 text-xs text-muted">{{ t('digest.lead') }}</p>
    </div>
    <QueryState :queries="[digest]">
      <form class="space-y-3" @submit.prevent="save">
        <label class="flex items-center gap-2 text-sm">
          <input v-model="receive" type="checkbox" />
          {{ t('digest.receive') }}
        </label>
        <template v-if="receive">
          <div class="w-32 space-y-1.5">
            <label :for="`${id}-time`" class="block text-sm font-medium">
              {{ t('digest.sendAt') }}
            </label>
            <input :id="`${id}-time`" v-model="sendAt" type="time" required :class="inputClass" />
          </div>
          <fieldset class="space-y-1">
            <legend class="text-sm font-medium">{{ t('digest.include') }}</legend>
            <label class="flex items-center gap-2 text-sm">
              <input v-model="sla" type="checkbox" />
              {{ t('digest.sla') }}
            </label>
            <label class="flex items-center gap-2 text-sm">
              <input v-model="assigned" type="checkbox" />
              {{ t('digest.assigned') }}
            </label>
            <label class="flex items-center gap-2 text-sm">
              <input v-model="teamUnassigned" type="checkbox" />
              {{ t('digest.teamUnassigned') }}
            </label>
          </fieldset>
        </template>
        <div class="flex items-center gap-3">
          <button type="submit" :class="primaryButtonClass" :disabled="pending || noneChosen">
            {{ t('digest.save') }}
          </button>
          <p v-if="saved" role="status" class="text-sm text-secondary">{{ t('digest.saved') }}</p>
        </div>
        <p v-if="noneChosen" class="text-sm text-danger">{{ t('digest.needOne') }}</p>
        <p v-if="failed" role="alert" class="text-sm text-danger">{{ t('digest.failed') }}</p>
      </form>
    </QueryState>
  </section>
</template>
