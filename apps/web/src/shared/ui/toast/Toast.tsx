import { Alert, AlertTitle } from '@mui/material'
import { useEffect } from 'react'

export type ToastSeverity = 'success' | 'error' | 'info' | 'warning'

export interface ToastInput {
  severity: ToastSeverity
  message: string
  title?: string
  duration?: number
}

export interface Toast extends ToastInput {
  id: number
}

interface ToastItemProps {
  toast: Toast
  onClose: () => void
}

function ToastItem({ toast, onClose }: ToastItemProps) {
  const { message, title, severity, duration } = toast

  useEffect(() => {
    const timer = setTimeout(onClose, duration)
    return () => clearTimeout(timer)
  }, [onClose, duration])

  return (
    <Alert
      variant="filled"
      severity={severity}
      onClose={onClose}
      sx={{ width: '100%', boxShadow: 3 }}
    >
      {title ? <AlertTitle sx={{ mb: 0 }}>{title}</AlertTitle> : null}
      {message}
    </Alert>
  )
}

export default ToastItem