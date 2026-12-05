// Snackbar (one at a time, with an optional action such as Undo), toasts for changes made on the
// phone, and the promise-based dialog host.
import type { CategoryDto, DuplicateDto } from '../api/types'

export interface SnackAction {
  label: string
  run: () => void
}

export interface Snack {
  id: number
  message: string
  action?: SnackAction
  /** Set when the action is an undo/redo, so Ctrl+Z can trigger it. */
  undoable?: boolean
}

export interface Toast {
  id: number
  message: string
  sub: string
  leaving: boolean
}

export type DuplicateChoice = { action: 'cancel' } | { action: 'anyway' } | { action: 'open'; mangaId: number } | { action: 'migrate'; fromMangaId: number }

export type DialogSpec =
  | {
      kind: 'categories'
      title: string
      body: string
      confirm: string
      categories: CategoryDto[]
      checked: number[]
      defaultIds: number[]
      resolve: (ids: number[] | null) => void
    }
  | {
      kind: 'duplicates'
      title: string
      sourceName: string
      duplicates: DuplicateDto[]
      resolve: (choice: DuplicateChoice) => void
    }
  | {
      kind: 'confirm'
      title: string
      body: string
      confirm: string
      resolve: (ok: boolean) => void
    }

let nextId = 1

class UiState {
  snack = $state<Snack | null>(null)
  toasts = $state<Toast[]>([])
  dialog = $state<DialogSpec | null>(null)
  private snackTimer: ReturnType<typeof setTimeout> | undefined

  showSnack(message: string, action?: SnackAction, undoable = false): void {
    clearTimeout(this.snackTimer)
    this.snack = { id: nextId++, message, action, undoable }
    this.snackTimer = setTimeout(() => (this.snack = null), action ? 8000 : 4000)
  }

  dismissSnack(): void {
    clearTimeout(this.snackTimer)
    this.snack = null
  }

  /** Ctrl+Z: runs the snackbar's undo if there is one. */
  triggerUndo(): boolean {
    const s = this.snack
    if (!s?.undoable || !s.action) return false
    this.dismissSnack()
    s.action.run()
    return true
  }

  toast(message: string, sub: string): void {
    const id = nextId++
    this.toasts = [...this.toasts.slice(-3), { id, message, sub, leaving: false }]
    setTimeout(() => {
      this.toasts = this.toasts.map((x) => (x.id === id ? { ...x, leaving: true } : x))
      setTimeout(() => (this.toasts = this.toasts.filter((x) => x.id !== id)), 260)
    }, 4200)
  }

  askCategories(spec: Omit<Extract<DialogSpec, { kind: 'categories' }>, 'kind' | 'resolve'>): Promise<number[] | null> {
    return this.openDialog<number[] | null>((resolve) => ({ kind: 'categories', ...spec, resolve }), null)
  }

  askDuplicates(spec: Omit<Extract<DialogSpec, { kind: 'duplicates' }>, 'kind' | 'resolve'>): Promise<DuplicateChoice> {
    return this.openDialog<DuplicateChoice>((resolve) => ({ kind: 'duplicates', ...spec, resolve }), { action: 'cancel' })
  }

  confirm(spec: Omit<Extract<DialogSpec, { kind: 'confirm' }>, 'kind' | 'resolve'>): Promise<boolean> {
    return this.openDialog<boolean>((resolve) => ({ kind: 'confirm', ...spec, resolve }), false)
  }

  private cancelValue: unknown = null

  /** Opens a dialog and resolves with what the user chose. Opening another one cancels this one. */
  private openDialog<R>(build: (resolve: (v: R) => void) => DialogSpec, cancelled: R): Promise<R> {
    this.closeDialog()
    return new Promise<R>((resolve) => {
      this.dialog = build(resolve)
      this.cancelValue = cancelled
    })
  }

  /** Esc, scrim click, Cancel, or losing the connection. */
  closeDialog(): void {
    const d = this.dialog
    if (!d) return
    this.dialog = null
    ;(d.resolve as (v: unknown) => void)(this.cancelValue)
  }

  resolveDialog(value: unknown): void {
    const d = this.dialog
    if (!d) return
    this.dialog = null
    ;(d.resolve as (v: unknown) => void)(value)
  }
}

export const ui = new UiState()
