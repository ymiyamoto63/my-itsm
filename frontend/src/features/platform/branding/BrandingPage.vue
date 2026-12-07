<script setup lang="ts">
import { ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { logoUrl, useBranding, useRemoveLogo, useRename, useSetLogo } from './api'
import { logoProblem, logoTypes, type LogoProblem } from './logo-file'
import AppPage from '@/shared/ui/AppPage.vue'

const nameLimit = 100

const { t } = useI18n()
const branding = useBranding()
const rename = useRename()
const setLogo = useSetLogo()
const removeLogo = useRemoveLogo()

const name = ref('')
const pickProblem = ref<LogoProblem | null>(null)

watch(
  () => branding.data.value?.name,
  (current) => {
    name.value = current ?? ''
  },
  { immediate: true },
)

function saveName() {
  rename.mutate(name.value)
}

function pickLogo(event: Event) {
  const picker = event.target as HTMLInputElement
  const file = picker.files?.[0]
  picker.value = ''
  if (file === undefined) return
  pickProblem.value = logoProblem(file)
  if (pickProblem.value === null) setLogo.mutate(file)
}
</script>

<template>
  <AppPage width="narrow" :title="t('branding.title')" :lead="t('branding.lead')">
    <div class="mt-6 space-y-6">
      <QueryState :queries="[branding]">
        <form
          :class="[cardClass, 'space-y-3 p-5']"
          aria-labelledby="branding-name-title"
          @submit.prevent="saveName"
        >
          <h2 id="branding-name-title" class="text-base font-semibold">
            {{ t('branding.name.title') }}
          </h2>
          <label class="block space-y-1 text-sm font-medium">
            <span>{{ t('branding.name.label') }}</span>
            <input v-model="name" required :maxlength="nameLimit" :class="inputClass" />
          </label>
          <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('branding.name.hint') }}</p>
          <div class="flex items-center gap-3">
            <button type="submit" :class="primaryButtonClass" :disabled="rename.isPending.value">
              {{ t('branding.name.save') }}
            </button>
            <p
              v-if="rename.isSuccess.value"
              role="status"
              class="text-sm text-emerald-700 dark:text-emerald-300"
            >
              {{ t('branding.name.saved') }}
            </p>
            <p
              v-if="rename.error.value"
              role="alert"
              class="text-sm text-red-600 dark:text-red-400"
            >
              {{ t('branding.name.failed') }}
            </p>
          </div>
        </form>
        <section :class="[cardClass, 'space-y-3 p-5']" aria-labelledby="branding-logo-title">
          <h2 id="branding-logo-title" class="text-base font-semibold">
            {{ t('branding.logo.title') }}
          </h2>
          <div class="flex items-center gap-4">
            <img
              v-if="branding.data.value && logoUrl(branding.data.value) !== null"
              :src="logoUrl(branding.data.value) ?? ''"
              :alt="t('branding.logo.current')"
              class="size-16 rounded-lg border border-slate-200 object-contain dark:border-slate-700"
            />
            <p v-else class="text-sm text-slate-500 dark:text-slate-400">
              {{ t('branding.logo.none') }}
            </p>
          </div>
          <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('branding.logo.hint') }}</p>
          <div class="flex flex-wrap items-center gap-3">
            <label :class="[secondaryButtonClass, 'cursor-pointer']">
              {{ t('branding.logo.choose') }}
              <input
                type="file"
                class="sr-only"
                :accept="logoTypes.join(',')"
                :disabled="setLogo.isPending.value"
                @change="pickLogo"
              />
            </label>
            <button
              v-if="branding.data.value?.logoUpdatedAt"
              type="button"
              :class="secondaryButtonClass"
              :disabled="removeLogo.isPending.value"
              @click="removeLogo.mutate()"
            >
              {{ t('branding.logo.remove') }}
            </button>
          </div>
          <p
            v-if="pickProblem === 'type'"
            role="alert"
            class="text-sm text-red-600 dark:text-red-400"
          >
            {{ t('branding.logo.wrongType') }}
          </p>
          <p
            v-if="pickProblem === 'size'"
            role="alert"
            class="text-sm text-red-600 dark:text-red-400"
          >
            {{ t('branding.logo.tooLarge') }}
          </p>
          <p
            v-if="setLogo.error.value || removeLogo.error.value"
            role="alert"
            class="text-sm text-red-600 dark:text-red-400"
          >
            {{ t('branding.logo.failed') }}
          </p>
        </section>
      </QueryState>
    </div>
  </AppPage>
</template>
