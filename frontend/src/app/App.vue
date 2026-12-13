<script setup lang="ts">
import {
  BrandMark,
  ServiceDeskName,
  useBrandColorOnPage,
  useServiceDeskName,
} from '@/features/platform/branding'
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import { z } from 'zod'
import {
  DialogContent,
  DialogDescription,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
  DialogTrigger,
} from 'reka-ui'
import { AnnouncementBell } from '@/features/self-service/announcement'
import {
  AssistantButton,
  AssistantPanel,
  forgetConversationWhenUserChanges,
  useAssistantPanel,
  useAssistantStatus,
} from '@/features/platform/assistant'
import { isStaff, useCurrentUser } from '@/features/platform/auth'
import { MajorIncidentBanner } from '@/features/itsm/major-incident'
import { useOpenAlertTotal } from '@/features/alerting/alert'
import { useItServices } from '@/features/platform/it-service'
import { useQueueView } from '@/features/service-desk/queue'
import { useApprovals, useReplyApprovals, useRequestUpdates } from '@/features/service-desk/request'
import AppIcon from '@/shared/ui/AppIcon.vue'
import ConfirmHost from '@/shared/ui/ConfirmHost.vue'
import ToastHost from '@/shared/ui/ToastHost.vue'
import { useDocumentTitle } from '@/shared/ui/page-title'
import { readStored, writeStored } from '@/shared/ui/stored'
import CommandPalette from './CommandPalette.vue'
import MainNav from './MainNav.vue'
import { useCurrentPlace } from './active-route'
import { navigationFor } from './navigation'
import UserMenu from './UserMenu.vue'

const { t } = useI18n()
useBrandColorOnPage()
const route = useRoute()
const { data: user } = useCurrentUser()
const signedIn = computed(
  () => !route.meta.public && user.value !== null && user.value !== undefined,
)
useRequestUpdates(() => user.value?.id)
forgetConversationWhenUserChanges(() => user.value?.id)
const { open: assistantOpen } = useAssistantPanel()
const { data: assistant } = useAssistantStatus(
  () => user.value !== undefined && user.value !== null,
)
const approvals = useApprovals(signedIn)
const staffSignedIn = computed(
  () =>
    signedIn.value && user.value !== null && user.value !== undefined && isStaff(user.value.role),
)
const replyApprovals = useReplyApprovals(staffSignedIn)
const unassigned = useQueueView('UNASSIGNED', staffSignedIn)
const openAlerts = useOpenAlertTotal(staffSignedIn)
const itServices = useItServices(staffSignedIn)
const managesServices = computed(
  () => itServices.data.value?.some((itService) => itService.manageable) === true,
)
const groups = computed(() =>
  user.value
    ? navigationFor(t, user.value.role, {
        approvals:
          (approvals.data.value?.length ?? 0) +
          (staffSignedIn.value ? (replyApprovals.data.value?.length ?? 0) : 0),
        unassigned: staffSignedIn.value ? unassigned.data.value?.length : undefined,
        openAlerts: staffSignedIn.value ? openAlerts.value : undefined,
        managesServices: managesServices.value,
      })
    : [],
)

const everyPage = computed(() =>
  user.value
    ? navigationFor(
        t,
        user.value.role,
        { approvals: 1, managesServices: managesServices.value },
        'everywhere',
      )
    : [],
)
const palette = ref<InstanceType<typeof CommandPalette>>()
const place = useCurrentPlace(() => everyPage.value)
const serviceDeskName = useServiceDeskName()
useDocumentTitle(
  () => place.value?.item ?? '',
  () => serviceDeskName.value,
)

const collapsedKey = 'nav.collapsed'
const collapsed = ref(readStored(collapsedKey, z.boolean(), false))
function toggleCollapsed() {
  collapsed.value = !collapsed.value
  writeStored(collapsedKey, collapsed.value)
}

const drawerOpen = ref(false)
watch(
  () => route.fullPath,
  () => {
    drawerOpen.value = false
  },
)

const iconButtonClass =
  'flex size-9 items-center justify-center rounded-full text-secondary transition hover:bg-sunken'
</script>

<template>
  <RouterView v-if="route.meta.public" />
  <div v-else class="flex min-h-dvh">
    <a
      href="#main"
      class="sr-only z-50 rounded-lg bg-surface px-4 py-2 text-sm font-medium text-primary shadow focus:not-sr-only focus:fixed focus:top-2 focus:left-2"
      >{{ t('nav.skipToMain') }}</a
    >
    <aside
      v-if="user"
      class="sticky top-0 hidden h-dvh shrink-0 flex-col border-r border-line bg-surface transition-[width] lg:flex"
      :class="collapsed ? 'w-16' : 'w-60'"
    >
      <RouterLink
        to="/"
        class="flex h-14 shrink-0 items-center gap-2 px-5 text-sm font-semibold text-primary"
      >
        <BrandMark />
        <span :class="['truncate', collapsed ? 'sr-only' : '']"><ServiceDeskName /></span>
      </RouterLink>
      <div class="min-h-0 flex-1 overflow-y-auto px-2 py-2">
        <MainNav :groups="groups" :collapsed="collapsed" />
      </div>
      <button
        type="button"
        class="m-2 flex items-center gap-3 rounded-lg px-3 py-2 text-sm text-muted transition hover:bg-sunken"
        :class="collapsed ? 'justify-center' : ''"
        :aria-label="collapsed ? t('nav.expand') : t('nav.collapse')"
        :aria-expanded="!collapsed"
        @click="toggleCollapsed"
      >
        <AppIcon :name="collapsed ? 'panel-expand' : 'panel-collapse'" />
        <span v-if="!collapsed">{{ t('nav.collapse') }}</span>
      </button>
    </aside>

    <div class="flex min-w-0 flex-1 flex-col">
      <header class="sticky top-0 z-10 border-b border-line bg-surface/80 backdrop-blur">
        <div class="flex h-14 items-center gap-2 px-4 sm:px-6">
          <DialogRoot v-if="user" v-model:open="drawerOpen">
            <DialogTrigger :class="[iconButtonClass, 'lg:hidden']" :aria-label="t('nav.open')">
              <AppIcon name="menu" />
            </DialogTrigger>
            <DialogPortal>
              <DialogOverlay class="animate-fade fixed inset-0 z-40 bg-scrim/40 backdrop-blur-xs" />
              <DialogContent
                class="animate-pop fixed inset-y-0 left-0 z-50 flex w-72 max-w-[85vw] flex-col bg-surface shadow-xl"
              >
                <div class="flex h-14 shrink-0 items-center justify-between px-4">
                  <DialogTitle
                    class="flex min-w-0 items-center gap-2 text-sm font-semibold text-primary"
                    ><BrandMark /><span class="truncate"><ServiceDeskName /></span
                  ></DialogTitle>
                  <button
                    type="button"
                    :class="iconButtonClass"
                    :aria-label="t('nav.close')"
                    @click="drawerOpen = false"
                  >
                    <AppIcon name="close" />
                  </button>
                </div>
                <DialogDescription class="sr-only">{{ t('nav.main') }}</DialogDescription>
                <div class="min-h-0 flex-1 overflow-y-auto px-2 pb-4">
                  <MainNav :groups="groups" :collapsed="false" />
                </div>
              </DialogContent>
            </DialogPortal>
          </DialogRoot>
          <RouterLink
            to="/"
            class="min-w-0 truncate text-sm font-semibold whitespace-nowrap text-primary lg:hidden"
            ><ServiceDeskName
          /></RouterLink>
          <nav
            v-if="place"
            :aria-label="t('nav.place')"
            class="hidden min-w-0 items-center gap-1.5 text-sm lg:flex"
          >
            <span class="text-muted">{{ place.group }}</span>
            <span aria-hidden="true" class="text-faint">/</span>
            <span class="truncate font-medium text-ink-soft">{{ place.item }}</span>
          </nav>
          <div class="flex-1" />
          <button
            v-if="user"
            type="button"
            class="hidden w-72 items-center gap-2 rounded-lg border border-line bg-surface px-3 py-1.5 text-sm whitespace-nowrap text-ink-soft transition hover:bg-sunken md:flex"
            :title="t('nav.palette.hint')"
            aria-keyshortcuts="/ Control+K Meta+K"
            @click="palette?.show()"
          >
            <AppIcon name="search" class="size-4! text-faint" />
            {{ t('nav.palette.open') }}
            <kbd
              aria-hidden="true"
              class="ml-auto rounded border border-line px-1.5 font-sans text-xs"
              >/</kbd
            >
          </button>
          <template v-if="user">
            <AssistantButton v-if="assistant?.enabled" />
            <AnnouncementBell />
            <UserMenu :user="user" />
          </template>
        </div>
        <MajorIncidentBanner v-if="user && isStaff(user.role)" />
      </header>
      <main id="main" tabindex="-1" class="min-w-0 flex-1">
        <RouterView />
      </main>
    </div>
    <AssistantPanel
      v-if="user && assistant?.enabled && assistantOpen"
      :role="user.role"
      :connected="assistant.connected"
    />
    <CommandPalette v-if="user" ref="palette" :groups="everyPage" :staff="isStaff(user.role)" />
    <ConfirmHost />
    <ToastHost />
  </div>
</template>
