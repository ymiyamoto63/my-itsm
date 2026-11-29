export const thumbnailTypes = ['image/png', 'image/jpeg', 'image/gif', 'image/webp']
export const maxThumbnailBytes = 2 * 1024 * 1024

export type ThumbnailProblem = 'type' | 'size'

export function thumbnailProblem(file: File): ThumbnailProblem | null {
  if (!thumbnailTypes.includes(file.type)) return 'type'
  if (file.size > maxThumbnailBytes) return 'size'
  return null
}
