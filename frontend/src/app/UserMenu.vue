<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import {
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuPortal,
  DropdownMenuRoot,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from 'reka-ui'
import { useSignOut, type CurrentUser } from '@/features/platform/auth'
import AppIcon from '@/shared/ui/AppIcon.vue'
import { cardClass } from '@/shared/ui/classes'

const props = defineProps<{ user: CurrentUser }>()

const { t } = useI18n()
const router = useRouter()
const signOut = useSignOut()
const initial = computed(() => props.user.displayName.trim().charAt(0).toUpperCase() || '?')

const itemClass =
  'flex cursor-pointer items-center gap-2 rounded-md px-2 py-1.5 text-slate-700 outline-none data-highlighted:bg-slate-100 data-disabled:opacity-50 dark:text-slate-200 dark:data-highlighted:bg-slate-800'

async function signOutAndLeave() {
  await signOut.mutateAsync()
  await router.replace({ name: 'sign-in' })
}
</script>

<template>
  <DropdownMenuRoot :modal="false">
    <DropdownMenuTrigger
      :aria-label="t('nav.userMenu')"
      class="flex items-center gap-2 rounded-full py-1 pr-1 pl-1 text-sm leading-8 transition hover:bg-slate-100 sm:pr-3 dark:hover:bg-slate-800"
    >
      <span
        aria-hidden="true"
        class="flex size-8 items-center justify-center rounded-full bg-brand-600 text-sm font-semibold text-white"
        >{{ initial }}</span
      >
      <span
        data-test="user-name"
        class="hidden max-w-40 truncate font-medium text-slate-700 sm:inline dark:text-slate-200"
        >{{ user.displayName }}</span
      >
    </DropdownMenuTrigger>
    <DropdownMenuPortal>
      <DropdownMenuContent
        align="end"
        :side-offset="6"
        :class="[cardClass, 'z-30 w-64 p-1.5 text-sm']"
      >
        <DropdownMenuLabel class="px-2 py-1.5">
          <p class="truncate font-semibold">{{ user.displayName }}</p>
          <p class="truncate text-xs text-slate-500 dark:text-slate-400">{{ user.email }}</p>
          <span
            class="mt-1.5 inline-block rounded-full bg-brand-50 px-2 py-0.5 text-xs text-brand-700 dark:bg-brand-500/15 dark:text-brand-100"
          >
            {{ t(`role.${user.role}`) }}
          </span>
        </DropdownMenuLabel>
        <DropdownMenuSeparator class="my-1 h-px bg-slate-200 dark:bg-slate-800" />
        <DropdownMenuItem as-child :class="itemClass">
          <RouterLink :to="{ name: 'account' }">
            <AppIcon name="user" />
            {{ t('nav.account') }}
          </RouterLink>
        </DropdownMenuItem>
        <DropdownMenuItem
          :class="itemClass"
          :disabled="signOut.isPending.value"
          @select="signOutAndLeave"
        >
          <AppIcon name="sign-out" />
          {{ t('auth.signOut') }}
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenuPortal>
  </DropdownMenuRoot>
</template>
