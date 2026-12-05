<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCurrentUser } from '@/features/platform/auth'
import { canManage, useDepartments } from '@/features/platform/department'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, emptyStateClass, inputClass } from '@/shared/ui/classes'
import { useOnCall } from './api'
import RotationEditor from './RotationEditor.vue'

const { t } = useI18n()
const { data: user } = useCurrentUser()
const departments = useDepartments()
const departmentId = ref('')

watch(
  [() => departments.data.value, () => user.value?.id],
  ([loaded, me]) => {
    if (departmentId.value === '' && loaded && loaded.length > 0) {
      const mine = loaded.find((department) =>
        department.members.some((member) => member.id === me),
      )
      departmentId.value = (mine ?? loaded[0])?.id ?? ''
    }
  },
  { immediate: true },
)

const schedule = useOnCall(departmentId)
const manages = computed(() => {
  const department = departments.data.value?.find(
    (candidate) => candidate.id === departmentId.value,
  )
  return (
    department !== undefined &&
    user.value !== null &&
    user.value !== undefined &&
    canManage(department, user.value)
  )
})
const zone = computed(() => schedule.data.value?.zone ?? 'UTC')
const timeFormat = computed(
  () =>
    new Intl.DateTimeFormat('ja-JP', {
      timeZone: zone.value,
      month: 'numeric',
      day: 'numeric',
      weekday: 'short',
      hour: '2-digit',
      minute: '2-digit',
    }),
)
const current = computed(() => schedule.data.value?.timeline[0])
const upcoming = computed(() => schedule.data.value?.timeline.slice(1) ?? [])

function time(instant: string) {
  return timeFormat.value.format(new Date(instant))
}
</script>

<template>
  <section class="mx-auto max-w-4xl px-6 py-8">
    <h1 class="text-xl font-semibold">{{ t('onCall.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('onCall.lead') }}</p>

    <QueryState :queries="[departments]">
      <div class="mt-6 max-w-xs space-y-1.5">
        <label for="on-call-department" class="block text-sm font-medium">
          {{ t('onCall.department') }}
        </label>
        <select id="on-call-department" v-model="departmentId" :class="inputClass">
          <option
            v-for="department in departments.data.value"
            :key="department.id"
            :value="department.id"
          >
            {{ department.name }}
          </option>
        </select>
      </div>

      <QueryState :queries="[schedule]">
        <div v-if="schedule.data.value" class="mt-6 space-y-6">
          <p class="text-xs text-slate-500 dark:text-slate-400">
            {{ t('onCall.zone', { zone: schedule.data.value.zone }) }}
          </p>
          <template v-if="schedule.data.value.rotation">
            <div :class="[cardClass, 'p-5']" role="region" :aria-label="t('onCall.now')">
              <h2 class="text-sm font-medium text-slate-500 dark:text-slate-400">
                {{ t('onCall.now') }}
              </h2>
              <p class="mt-1 flex flex-wrap items-center gap-2 text-2xl font-bold">
                {{ current?.user?.displayName ?? t('onCall.nobody') }}
                <span
                  v-if="current?.override"
                  class="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-800 dark:bg-amber-500/15 dark:text-amber-200"
                >
                  {{ t('onCall.overrideTag') }}
                </span>
              </p>
              <p v-if="current" class="mt-1 text-sm text-slate-500 dark:text-slate-400">
                {{ t('onCall.until', { time: time(current.endsAt) }) }}
              </p>
            </div>

            <div :class="[cardClass, 'p-5']">
              <h2 class="text-sm font-semibold">{{ t('onCall.upcoming') }}</h2>
              <ol
                :aria-label="t('onCall.upcoming')"
                class="mt-3 divide-y divide-slate-100 dark:divide-slate-800"
              >
                <li
                  v-for="shift in upcoming"
                  :key="shift.startsAt"
                  class="flex flex-wrap items-center justify-between gap-2 py-2 text-sm"
                >
                  <span class="text-slate-500 tabular-nums dark:text-slate-400">
                    {{ time(shift.startsAt) }} – {{ time(shift.endsAt) }}
                  </span>
                  <span class="flex items-center gap-2 font-medium">
                    {{ shift.user?.displayName ?? t('onCall.nobody') }}
                    <span
                      v-if="shift.override"
                      class="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-800 dark:bg-amber-500/15 dark:text-amber-200"
                    >
                      {{ t('onCall.overrideTag') }}
                    </span>
                  </span>
                </li>
              </ol>
            </div>
          </template>
          <div v-else :class="emptyStateClass">
            {{ t('onCall.noRotation') }}
            <template v-if="!manages">{{ t('onCall.askAdmin') }}</template>
          </div>

          <RotationEditor
            v-if="manages"
            :key="departmentId"
            :department-id="departmentId"
            :rotation="schedule.data.value.rotation"
          />
        </div>
      </QueryState>
    </QueryState>
  </section>
</template>
