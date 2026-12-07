import { computed } from 'vue'
import type { IconName } from '@/shared/ui/icons'
import { useItServices, type PortalColor, type PortalIcon, type ServiceLook } from './api'

export const serviceColorClass: Record<
  PortalColor,
  { text: string; soft: string; solid: string; ring: string }
> = {
  BLUE: {
    text: 'text-service-blue',
    soft: 'bg-service-blue/12',
    solid: 'bg-service-blue',
    ring: 'ring-service-blue/30',
  },
  TEAL: {
    text: 'text-service-teal',
    soft: 'bg-service-teal/12',
    solid: 'bg-service-teal',
    ring: 'ring-service-teal/30',
  },
  GREEN: {
    text: 'text-service-green',
    soft: 'bg-service-green/12',
    solid: 'bg-service-green',
    ring: 'ring-service-green/30',
  },
  VIOLET: {
    text: 'text-service-violet',
    soft: 'bg-service-violet/12',
    solid: 'bg-service-violet',
    ring: 'ring-service-violet/30',
  },
  ROSE: {
    text: 'text-service-rose',
    soft: 'bg-service-rose/12',
    solid: 'bg-service-rose',
    ring: 'ring-service-rose/30',
  },
  AMBER: {
    text: 'text-service-amber',
    soft: 'bg-service-amber/12',
    solid: 'bg-service-amber',
    ring: 'ring-service-amber/30',
  },
}

export const serviceIconName: Record<PortalIcon, IconName> = {
  HEADSET: 'headset',
  NETWORK: 'network',
  CLOUD: 'cloud',
  SHIELD: 'shield',
  SERVER: 'server',
  MONITOR: 'monitor',
  KEY: 'key',
  MAIL: 'mail',
  DATABASE: 'database',
  PHONE: 'phone',
}

export function useServiceLooks() {
  const itServices = useItServices()
  const looks = computed(
    () =>
      new Map<string, ServiceLook>(
        (itServices.data.value ?? []).map((itService) => [itService.key, itService.portal]),
      ),
  )
  return (key: string) => looks.value.get(key)
}
