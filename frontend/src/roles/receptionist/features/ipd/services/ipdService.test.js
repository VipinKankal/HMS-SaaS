import { describe, expect, it } from 'vitest'
import { collectionFromResponse } from './ipdService.js'

describe('IPD collection response normalization', () => {
  it('accepts populated, empty, and paginated API collections', () => {
    expect(collectionFromResponse([{ id: 'a' }], 'admissions')).toEqual([{ id: 'a' }])
    expect(collectionFromResponse({ content: [] }, 'admissions')).toEqual([])
    expect(collectionFromResponse({ content: [{ id: 'a' }], totalElements: 1 }, 'admissions')).toEqual([{ id: 'a' }])
  })

  it('rejects malformed responses instead of presenting them as an empty list', () => {
    expect(() => collectionFromResponse({ totalElements: 1 }, 'admissions')).toThrow('invalid collection response')
  })
})
