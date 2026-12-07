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
import {
  brandColors,
  logoUrl,
  useBranding,
  useRecolor,
  useRemoveLogo,
  useRename,
  useSetLogo,
  type BrandColor,
} from './api'
import { logoProblem, logoTypes, type LogoProblem } from './logo-file'
import AppPage from '@/shared/ui/AppPage.vue'

const nameLimit = 100

const { t } = useI18n()
const branding = useBranding()
const rename = useRename()
const recolor = useRecolor()
const swatch: Record<BrandColor, string> = {
  INDIGO: 'bg-swatch-indigo',
  BLUE: 'bg-swatch-blue',
  TEAL: 'bg-swatch-teal',
  GREEN: 'bg-swatch-green',
  VIOLET: 'bg-swatch-violet',
  ROSE: 'bg-swatch-rose',
  SLATE: 'bg-swatch-slate',
}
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
          <p class="text-xs text-muted">{{ t('branding.name.hint') }}</p>
          <div class="flex items-center gap-3">
            <button type="submit" :class="primaryButtonClass" :disabled="rename.isPending.value">
              {{ t('branding.name.save') }}
            </button>
            <p v-if="rename.isSuccess.value" role="status" class="text-sm text-success">
              {{ t('branding.name.saved') }}
            </p>
            <p v-if="rename.error.value" role="alert" class="text-sm text-danger">
              {{ t('branding.name.failed') }}
            </p>
          </div>
        </form>
        <section :class="[cardClass, 'space-y-3 p-5']" aria-labelledby="branding-color-title">
          <h2 id="branding-color-title" class="text-base font-semibold">
            {{ t('branding.color.title') }}
          </h2>
          <p class="text-xs text-muted">{{ t('branding.color.hint') }}</p>
          <fieldset class="flex flex-wrap gap-2" :aria-label="t('branding.color.title')">
            <label
              v-for="option in brandColors"
              :key="option"
              class="flex cursor-pointer items-center gap-2 rounded-lg px-3 py-1.5 text-sm ring-1 ring-line has-checked:ring-2 has-checked:ring-primary"
            >
              <input
                type="radio"
                name="brand-color"
                class="sr-only"
                :value="option"
                :checked="branding.data.value?.color === option"
                :disabled="recolor.isPending.value"
                @change="recolor.mutate(option)"
              />
              <span aria-hidden="true" :class="['size-3 rounded-full', swatch[option]]" />
              {{ t(`branding.color.colors.${option}`) }}
            </label>
          </fieldset>
          <p v-if="recolor.isSuccess.value" role="status" class="text-sm text-success">
            {{ t('branding.color.saved') }}
          </p>
          <p v-if="recolor.error.value" role="alert" class="text-sm text-danger">
            {{ t('branding.color.failed') }}
          </p>
        </section>
        <section :class="[cardClass, 'space-y-3 p-5']" aria-labelledby="branding-logo-title">
          <h2 id="branding-logo-title" class="text-base font-semibold">
            {{ t('branding.logo.title') }}
          </h2>
          <div class="flex items-center gap-4">
            <img
              v-if="branding.data.value && logoUrl(branding.data.value) !== null"
              :src="logoUrl(branding.data.value) ?? ''"
              :alt="t('branding.logo.current')"
              class="size-16 rounded-lg border border-line object-contain"
            />
            <p v-else class="text-sm text-muted">
              {{ t('branding.logo.none') }}
            </p>
          </div>
          <p class="text-xs text-muted">{{ t('branding.logo.hint') }}</p>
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
          <p v-if="pickProblem === 'type'" role="alert" class="text-sm text-danger">
            {{ t('branding.logo.wrongType') }}
          </p>
          <p v-if="pickProblem === 'size'" role="alert" class="text-sm text-danger">
            {{ t('branding.logo.tooLarge') }}
          </p>
          <p
            v-if="setLogo.error.value || removeLogo.error.value"
            role="alert"
            class="text-sm text-danger"
          >
            {{ t('branding.logo.failed') }}
          </p>
        </section>
      </QueryState>
    </div>
  </AppPage>
</template>
