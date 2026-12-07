import { useContext } from 'react'
import { ToastContext, type ToastContextValue } from '@/shared/ui/toast/toastContext'

function useToast(): ToastContextValue {
  const context = useContext(ToastContext)

  if (!context) {
    throw new Error('useToast debe usarse dentro de <ToastProvider>')
  }

  return context
}

export default useToast