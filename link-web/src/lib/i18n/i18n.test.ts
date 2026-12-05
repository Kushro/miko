import { describe, expect, it } from 'vitest'
import { en } from './en'
import { es } from './es'
import { deviceNameFromUA, pickLang } from './index'

describe('i18n', () => {
  it('picks Spanish for any es-*, English otherwise', () => {
    expect(pickLang(['es-MX', 'en'])).toBe('es')
    expect(pickLang(['de-DE', 'es'])).toBe('es')
    expect(pickLang(['en-GB'])).toBe('en')
    expect(pickLang(['fr-FR'])).toBe('en')
    expect(pickLang([])).toBe('en')
  })

  it('has the same keys in both languages', () => {
    expect(Object.keys(es).sort()).toEqual(Object.keys(en).sort())
    expect(Object.keys(es.error).sort()).toEqual(Object.keys(en.error).sort())
  })

  it('pluralises and quotes per language', () => {
    expect(es.moved(1, 'Frieren', 'Leyendo', false)).toBe('«Frieren» movido a «Leyendo»')
    expect(es.moved(3, '', 'Leyendo', true)).toBe('3 títulos añadidos a «Leyendo»')
    expect(en.moved(2, '', 'Reading', false)).toBe('2 titles moved to “Reading”')
    expect(es.pairWrong(1)).toBe('Código incorrecto o caducado. Te queda 1 intento.')
    expect(es.list(['a', 'b', 'c'])).toBe('a, b y c')
  })

  it('names the device from the user agent', () => {
    const chromeLinux = 'Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36'
    const firefoxWin = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0'
    const edge = 'Mozilla/5.0 (Windows NT 10.0) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36 Edg/131.0'
    expect(deviceNameFromUA(chromeLinux, es)).toBe('Chrome en Linux')
    expect(deviceNameFromUA(firefoxWin, en)).toBe('Firefox on Windows')
    expect(deviceNameFromUA(edge, en)).toBe('Edge on Windows')
  })

  it('only claims trackers were updated when the response says so', () => {
    expect(es.chapterFinished('Capítulo 1', false)).toBe('Capítulo 1 leído.')
    expect(es.chapterFinished('Capítulo 1', true)).toBe('Capítulo 1 leído. Seguimientos actualizados.')
    expect(en.chapterFinished('Chapter 1', false)).not.toContain('Trackers')
  })
})
