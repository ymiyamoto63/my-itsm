import { controlsWithoutPointer, expect, test, userMenu } from './fixtures'

for (const account of ['admin', 'customer'] as const) {
  test(`every clickable control shows the pointer cursor on the ${account} menu pages`, async ({
    page,
    signIn,
  }) => {
    await signIn(account)
    const menu = page.getByRole('navigation', { name: 'メインメニュー' })
    const links = await menu.getByRole('link').all()
    const found: string[] = []
    for (const link of links) {
      const name = (await link.textContent())?.trim() ?? ''
      await link.click()
      await expect(link).toHaveAttribute('aria-current', 'page')
      await expect(page.getByRole('main').getByRole('heading').first()).toBeVisible()
      found.push(...(await controlsWithoutPointer(page)).map((control) => `${name}: ${control}`))
    }
    await userMenu(page).click()
    await expect(page.getByRole('menu')).toBeVisible()
    found.push(...(await controlsWithoutPointer(page)).map((control) => `user menu: ${control}`))
    await page.keyboard.press('Escape')

    expect(found).toEqual([])
  })
}
