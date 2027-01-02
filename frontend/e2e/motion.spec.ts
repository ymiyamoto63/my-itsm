import type { Page } from '@playwright/test'
import { expect, test, userMenu } from './fixtures'

async function menuAnimation(page: Page) {
  await userMenu(page).click()
  const menu = page.getByRole('menu')
  await expect(menu).toBeVisible()
  return menu.evaluate((element) => {
    const style = getComputedStyle(element)
    return { name: style.animationName, duration: style.animationDuration }
  })
}

test('menus open with a short motion that stops when the OS asks for less motion', async ({
  page,
  signIn,
}) => {
  await signIn('network.lead', 'work')
  expect(await menuAnimation(page)).toEqual({ name: 'pop-in', duration: '0.15s' })

  await page.keyboard.press('Escape')
  await page.emulateMedia({ reducedMotion: 'reduce' })
  const reduced = await menuAnimation(page)
  expect(Number.parseFloat(reduced.duration)).toBeLessThan(0.001)
})
