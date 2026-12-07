import { createContext } from 'react'
import type { ToastInput } from '@/shared/ui/toast/Toast'

export interface ToastOptions {
  title?: string
  duration?: number
}

export interface ToastContextValue {
  show: (input: ToastInput) => void
  dismiss: (id: number) => void
  success: (message: string, options?: ToastOptions) => void
  error: (message: string, options?: ToastOptions) => void
  info: (message: string, options?: ToastOptions) => void
  warning: (message: string, options?: ToastOptions) => void
}

export const ToastContext = createContext<ToastContextValue | null>(null)