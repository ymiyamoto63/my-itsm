export const logoTypes = ['image/png', 'image/jpeg', 'image/gif', 'image/webp']
const maxLogoBytes = 512 * 1024

export type LogoProblem = 'type' | 'size'

export function logoProblem(file: File): LogoProblem | null {
  if (!logoTypes.includes(file.type)) return 'type'
  if (file.size > maxLogoBytes) return 'size'
  return null
}
