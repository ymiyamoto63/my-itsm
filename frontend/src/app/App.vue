<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { isStaff, useCurrentUser, useSignOut } from '@/features/auth'
import { MajorIncidentBanner } from '@/features/major-incident'
import { useRequestUpdates } from '@/features/request'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const { data: user } = useCurrentUser()
const signOut = useSignOut()
useRequestUpdates(() => user.value?.id)
const navItemClass =
  'whitespace-nowrap rounded-md px-2 py-1 text-slate-600 transition hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800'
const navItemActiveClass = 'bg-slate-100 dark:bg-slate-800'

function signOutAndLeave() {
  signOut.mutate(undefined, {
    onSuccess: () => {
      void router.replace({ name: 'sign-in' })
    },
  })
}
</script>

<template>
  <RouterView v-if="route.meta.public" />
  <div v-else class="min-h-dvh">
    <header
      class="sticky top-0 z-10 border-b border-slate-200 bg-white/80 backdrop-blur dark:border-slate-800 dark:bg-slate-900/80"
    >
      <div
        class="mx-auto flex min-h-14 max-w-7xl flex-wrap items-center justify-between gap-x-4 gap-y-1 px-6 py-2"
      >
        <RouterLink to="/" class="text-sm font-semibold text-brand-600">{{
          t('app.name')
        }}</RouterLink>
        <nav v-if="user" class="flex flex-wrap items-center gap-x-2 gap-y-1 text-sm">
          <RouterLink
            :to="{ name: 'my-requests' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('portal.myRequests') }}
          </RouterLink>
          <RouterLink
            :to="{ name: 'approvals' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('portal.approvals.nav') }}
          </RouterLink>
          <RouterLink
            v-if="isStaff(user.role)"
            :to="{ name: 'queue' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('queue.nav') }}
          </RouterLink>
          <RouterLink
            v-if="isStaff(user.role)"
            :to="{ name: 'change-schedule' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('queue.schedule.nav') }}
          </RouterLink>
          <RouterLink
            v-if="isStaff(user.role)"
            :to="{ name: 'on-call' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('onCall.nav') }}
          </RouterLink>
          <RouterLink
            v-if="isStaff(user.role)"
            :to="{ name: 'alerts' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('alert.nav') }}
          </RouterLink>
          <RouterLink
            v-if="isStaff(user.role)"
            :to="{ name: 'knowledge' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('knowledge.nav') }}
          </RouterLink>
          <RouterLink
            v-if="isStaff(user.role)"
            :to="{ name: 'assets' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('asset.nav') }}
          </RouterLink>
          <RouterLink
            v-if="isStaff(user.role)"
            :to="{ name: 'services' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('serviceCatalog.nav') }}
          </RouterLink>
          <RouterLink
            v-if="isStaff(user.role)"
            :to="{ name: 'major-incidents' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('majorIncident.nav') }}
          </RouterLink>
          <RouterLink
            v-if="isStaff(user.role)"
            :to="{ name: 'reports' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('report.nav') }}
          </RouterLink>
          <RouterLink
            v-if="isStaff(user.role)"
            :to="{ name: 'work-report' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('workLog.nav') }}
          </RouterLink>
          <RouterLink
            v-if="user.role === 'ADMIN'"
            :to="{ name: 'admin-projects' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('projectAdmin.nav') }}
          </RouterLink>
          <RouterLink
            v-if="user.role === 'ADMIN'"
            :to="{ name: 'admin-organizations' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('organization.nav') }}
          </RouterLink>
          <RouterLink
            v-if="user.role === 'ADMIN'"
            :to="{ name: 'admin-users' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('userAdmin.nav') }}
          </RouterLink>
          <RouterLink
            v-if="user.role === 'ADMIN'"
            :to="{ name: 'admin-announcements' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('announcement.nav') }}
          </RouterLink>
          <RouterLink
            v-if="user.role === 'ADMIN'"
            :to="{ name: 'admin-audit-log' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
          >
            {{ t('auditLog.nav') }}
          </RouterLink>
          <RouterLink
            :to="{ name: 'account' }"
            :class="navItemClass"
            :active-class="navItemActiveClass"
            :aria-label="t('account.nav', { name: user.displayName })"
          >
            <span class="font-medium text-slate-900 dark:text-slate-100">{{
              user.displayName
            }}</span>
            <span
              class="ml-2 rounded-full bg-brand-50 px-2 py-0.5 text-xs text-brand-700 dark:bg-brand-500/15 dark:text-brand-100"
            >
              {{ t(`role.${user.role}`) }}
            </span>
          </RouterLink>
          <button
            type="button"
            :class="navItemClass"
            :disabled="signOut.isPending.value"
            @click="signOutAndLeave"
          >
            {{ t('auth.signOut') }}
          </button>
        </nav>
      </div>
      <MajorIncidentBanner v-if="user && isStaff(user.role)" />
    </header>
    <main>
      <RouterView />
    </main>
  </div>
</template>
