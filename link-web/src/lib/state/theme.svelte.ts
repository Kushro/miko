// Light / dark / follow the system. The choice is stored per browser; "system" uses
// prefers-color-scheme through the CSS alone.
export type ThemeMode = 'system' | 'light' | 'dark'

const KEY = 'miko-link-theme'

function load(): ThemeMode {
  try {
    const v = localStorage.getItem(KEY)
    return v === 'light' || v === 'dark' ? v : 'system'
  } catch {
    return 'system'
  }
}

class Theme {
  mode = $state<ThemeMode>(load())

  apply(): void {
    const root = document.documentElement
    if (this.mode === 'system') root.removeAttribute('data-theme')
    else root.dataset.theme = this.mode
  }

  cycle(): void {
    this.mode = this.mode === 'system' ? 'light' : this.mode === 'light' ? 'dark' : 'system'
    try {
      if (this.mode === 'system') localStorage.removeItem(KEY)
      else localStorage.setItem(KEY, this.mode)
    } catch {
      // storage disabled: the choice lasts until reload
    }
    this.apply()
  }
}

export const theme = new Theme()
