<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCurrentUser } from '@/features/platform/auth'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import { confirmAction } from '@/shared/ui/confirm'
import QueryState from '@/shared/ui/QueryState.vue'
import { notify } from '@/shared/ui/toast'
import {
  FREEZE_NAME_LIMIT,
  useAddChangeFreeze,
  useChangeFreezes,
  useRemoveChangeFreeze,
  type ChangeFreeze,
} from './api'

const props = defineProps<{ window: { from: string; to: string } }>()

const { t } = useI18n()
const user = useCurrentUser()
const admin = computed(() => user.data.value?.role === 'ADMIN')
const freezes = useChangeFreezes(() => props.window)
const add = useAddChangeFreeze()
const removal = useRemoveChangeFreeze()

const name = ref('')
const start = ref('')
const end = ref('')

const format = new Intl.DateTimeFormat('ja-JP', {
  month: 'numeric',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
})

function period(freeze: ChangeFreeze): string {
  return t('change.freeze.period', {
    from: format.format(new Date(freeze.start)),
    to: format.format(new Date(freeze.end)),
  })
}

const ready = computed(
  () =>
    name.value.trim() !== '' && start.value !== '' && end.value !== '' && start.value < end.value,
)

const error = computed(() => {
  const failure = add.error.value ?? removal.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('change.freeze.failed')
})

function submit() {
  if (!ready.value) return
  add.mutate(
    {
      name: name.value.trim(),
      start: new Date(start.value).toISOString(),
      end: new Date(end.value).toISOString(),
    },
    {
      onSuccess: () => {
        name.value = ''
        start.value = ''
        end.value = ''
        notify(t('change.freeze.added'))
      },
    },
  )
}

async function removeFreeze(freeze: ChangeFreeze) {
  const confirmed = await confirmAction({
    message: t('change.freeze.removeConfirm', { name: freeze.name }),
    action: t('change.freeze.remove'),
    destructive: true,
  })
  if (confirmed) removal.mutate(freeze.id)
}
</script>

<template>
  <section :class="[cardClass, 'mt-6 space-y-3 p-5']" :aria-label="t('change.freeze.title')">
    <div>
      <h2 class="text-sm font-semibold">{{ t('change.freeze.title') }}</h2>
      <p class="mt-1 text-xs text-muted">{{ t('change.freeze.lead') }}</p>
    </div>
    <p v-if="error" role="alert" class="text-sm text-danger">{{ error }}</p>
    <QueryState :queries="[freezes]">
      <p v-if="(freezes.data.value ?? []).length === 0" class="text-sm text-muted">
        {{ t('change.freeze.none') }}
      </p>
      <ul v-else class="space-y-1">
        <li
          v-for="freeze in freezes.data.value"
          :key="freeze.id"
          class="flex flex-wrap items-center gap-2 text-sm"
        >
          <span class="font-medium">{{ freeze.name }}</span>
          <span class="font-mono text-xs text-muted">{{ period(freeze) }}</span>
          <button
            v-if="admin"
            type="button"
            :class="[secondaryButtonClass, 'ml-auto text-danger']"
            :aria-label="`${t('change.freeze.remove')} ${freeze.name}`"
            :disabled="removal.isPending.value"
            @click="removeFreeze(freeze)"
          >
            {{ t('change.freeze.remove') }}
          </button>
        </li>
      </ul>
    </QueryState>
    <form v-if="admin" class="space-y-3" @submit.prevent="submit">
      <div class="grid gap-3 sm:grid-cols-3">
        <div class="space-y-1.5">
          <label for="freeze-name" class="block text-xs font-medium">
            {{ t('change.freeze.name') }}
          </label>
          <input
            id="freeze-name"
            v-model="name"
            :maxlength="FREEZE_NAME_LIMIT"
            :class="inputClass"
          />
        </div>
        <div class="space-y-1.5">
          <label for="freeze-start" class="block text-xs font-medium">
            {{ t('change.freeze.start') }}
          </label>
          <input id="freeze-start" v-model="start" type="datetime-local" :class="inputClass" />
        </div>
        <div class="space-y-1.5">
          <label for="freeze-end" class="block text-xs font-medium">
            {{ t('change.freeze.end') }}
          </label>
          <input id="freeze-end" v-model="end" type="datetime-local" :class="inputClass" />
        </div>
      </div>
      <button type="submit" :class="primaryButtonClass" :disabled="!ready || add.isPending.value">
        {{ t('change.freeze.add') }}
      </button>
    </form>
  </section>
</template>
