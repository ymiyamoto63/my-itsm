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
  'flex cursor-pointer items-center gap-2 rounded-md px-2 py-1.5 text-ink-soft outline-none data-highlighted:bg-sunken data-disabled:opacity-50'

async function signOutAndLeave() {
  const signedOut = await signOut.mutateAsync().then(
    () => true,
    () => false,
  )
  if (signedOut) await router.replace({ name: 'sign-in' })
}
</script>

<template>
  <div class="contents">
    <p
      v-if="signOut.isError.value"
      role="alert"
      class="fixed top-16 right-4 z-50 rounded-lg bg-danger-soft px-3 py-2 text-sm text-danger-strong shadow-sm"
    >
      {{ t('auth.signOutFailed') }}
    </p>
    <DropdownMenuRoot :modal="false">
      <DropdownMenuTrigger
        class="flex items-center gap-2 rounded-full py-1 pr-1 pl-1 text-sm leading-8 transition hover:bg-sunken sm:pr-3"
      >
        <span
          aria-hidden="true"
          class="flex size-8 items-center justify-center rounded-full bg-brand-600 text-sm font-semibold text-on-accent"
          >{{ initial }}</span
        >
        <span
          data-test="user-name"
          class="hidden max-w-40 truncate font-medium text-ink-soft sm:inline"
          >{{ user.displayName }}</span
        >
        <span class="sr-only">{{ t('nav.userMenu') }}</span>
      </DropdownMenuTrigger>
      <DropdownMenuPortal>
        <DropdownMenuContent
          align="end"
          :side-offset="6"
          :class="[cardClass, 'z-30 w-64 p-1.5 text-sm']"
        >
          <DropdownMenuLabel class="px-2 py-1.5">
            <p class="truncate font-semibold">{{ user.displayName }}</p>
            <p class="truncate text-xs text-muted">{{ user.email }}</p>
            <span
              class="mt-1.5 inline-block rounded-full bg-brand-50 px-2 py-0.5 text-xs text-brand-700 dark:bg-brand-500/15 dark:text-brand-100"
            >
              {{ t(`role.${user.role}`) }}
            </span>
          </DropdownMenuLabel>
          <DropdownMenuSeparator class="my-1 h-px bg-line" />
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
  </div>
</template>
