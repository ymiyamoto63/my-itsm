import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { i18n } from '../i18n'
import { functionalSpec } from '../functional-spec'
import FunctionalSpecPage from '../FunctionalSpecPage.vue'

const parts = functionalSpec.flatMap((chapter) => [chapter, ...chapter.subsections])

describe('functional spec', () => {
  it('gives every chapter something to read', () => {
    const empty = functionalSpec
      .filter((chapter) => chapter.blocks.length + chapter.subsections.length === 0)
      .map((chapter) => chapter.title)

    expect(empty).toEqual([])
  })

  it('names every chapter and section once', () => {
    const titles = parts.map((part) => part.title)

    expect(titles.filter((title, index) => titles.indexOf(title) !== index)).toEqual([])
  })

  it('fills every row of a table to its headers', () => {
    const ragged = parts.flatMap((part) =>
      part.blocks.flatMap((block) =>
        block.kind === 'table'
          ? block.rows
              .filter((row) => row.length !== block.headers.length)
              .map((row) => `${part.title}: ${row.join(' | ')}`)
          : [],
      ),
    )

    expect(ragged).toEqual([])
  })

  it('lists every chapter in the contents and links it to the chapter', () => {
    const page = mount(FunctionalSpecPage, {
      global: { plugins: [i18n], stubs: { RouterLink: true } },
    })
    const contents = page.get('nav[aria-label="目次"]').findAll('a')

    expect(contents.map((link) => link.text())).toEqual(
      functionalSpec.map((chapter) => chapter.title),
    )
    expect(contents.map((link) => page.find(link.attributes('href') ?? '').exists())).not.toContain(
      false,
    )
  })
})
