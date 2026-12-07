import { useState } from 'react'

interface DiscardGuardOptions {
  title?: string
  description?: string
}

/**
 * Evita descartar cambios sin guardar por accidente.
 * Usar `requestClose` como `onClose` del modal y renderizar `<ConfirmDialog {...confirmProps} />`.
 */
export function useDiscardGuard(isDirty: boolean, onClose: () => void, options: DiscardGuardOptions = {}) {
  const [confirming, setConfirming] = useState(false)

  const requestClose = () => {
    if (isDirty) setConfirming(true)
    else onClose()
  }

  const confirmProps = {
    open: confirming,
    title: options.title ?? '¿Descartar cambios?',
    description: options.description ?? 'Los cambios que hiciste no se guardaron y se van a perder.',
    confirmLabel: 'Descartar',
    cancelLabel: 'Seguir editando',
    danger: true,
    onConfirm: () => {
      setConfirming(false)
      onClose()
    },
    onCancel: () => setConfirming(false),
  }

  return { requestClose, confirmProps }
}
