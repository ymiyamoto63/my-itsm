import { describe, expect, it } from 'vitest'
import { choicesOf, toggledChoice } from '../api'

describe('choicesOf', () => {
  it('reads one choice per line and skips blank lines', () => {
    expect(choicesOf(' 東京 \n\n大阪')).toEqual(['東京', '大阪'])
    expect(choicesOf('')).toEqual([])
  })
})

describe('toggledChoice', () => {
  const options = ['東京', '大阪', '福岡']

  it('adds a choice in the order of the options', () => {
    expect(toggledChoice('福岡', '東京', options)).toBe('東京\n福岡')
  })

  it('removes a choice that was chosen', () => {
    expect(toggledChoice('東京\n福岡', '東京', options)).toBe('福岡')
  })
})
