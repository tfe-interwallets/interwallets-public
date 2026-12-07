import { Box, Collapse } from '@mui/material'
import type { ReactNode } from 'react'
import { useCallback, useMemo, useRef, useState } from 'react'
import ToastItem, { type Toast, type ToastInput, type ToastSeverity } from '@/shared/ui/toast/Toast'
import { ToastContext, type ToastOptions } from '@/shared/ui/toast/toastContext'

const MAX_TOASTS = 4

const DEFAULT_DURATIONS: Record<ToastSeverity, number> = {
  success: 4000,
  info: 4000,
  warning: 5000,
  error: 6000,
}

function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([])
  const idRef = useRef(0)

  const dismiss = useCallback((id: number) => {
    setToasts((prev) => prev.filter((toast) => toast.id !== id))
  }, [])

  const show = useCallback((input: ToastInput) => {
    idRef.current += 1
    const toast: Toast = {
      id: idRef.current,
      ...input,
      duration: input.duration ?? DEFAULT_DURATIONS[input.severity],
    }
    setToasts((prev) => [...prev.slice(-(MAX_TOASTS - 1)), toast])
  }, [])

  const value = useMemo(() => {
    const notify = (severity: ToastSeverity) => {
      return (message: string, options?: ToastOptions) => {
        show({ severity, message, ...options })
      }
    }

    return {
      show,
      dismiss,
      success: notify('success'),
      error: notify('error'),
      info: notify('info'),
      warning: notify('warning'),
    }
  }, [show, dismiss])

  return (
    <ToastContext.Provider value={value}>
      {children}
      <Box
        sx={{
          position: 'fixed',
          bottom: 'calc(72px + env(safe-area-inset-bottom, 0px))',
          '@media (min-width: 880px)': { bottom: 24 },
          left: '50%',
          transform: 'translateX(-50%)',
          display: 'flex',
          flexDirection: 'column',
          gap: 1,
          width: 'min(100% - 32px, 440px)',
          zIndex: (theme) => theme.zIndex.snackbar,
        }}
      >
        {toasts.map((toast) => (
          <Collapse key={toast.id} in>
            <ToastItem toast={toast} onClose={() => dismiss(toast.id)} />
          </Collapse>
        ))}
      </Box>
    </ToastContext.Provider>
  )
}

export default ToastProvider
