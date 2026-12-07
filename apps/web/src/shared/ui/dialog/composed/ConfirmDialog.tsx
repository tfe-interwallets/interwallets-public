import type { ReactNode } from 'react'
import { CustomIcons } from '@/shared/icons'
import AppDialog from '@/shared/ui/dialog/core/AppDialog'
import DialogActionsBar from '@/shared/ui/dialog/core/DialogActionsBar'

interface ConfirmDialogProps {
  open: boolean
  title: ReactNode
  description?: ReactNode
  confirmLabel?: string
  cancelLabel?: string
  danger?: boolean
  loading?: boolean
  onConfirm: () => void
  onCancel: () => void
}

function ConfirmDialog({
  open,
  title,
  description,
  confirmLabel = 'Confirmar',
  cancelLabel = 'Cancelar',
  danger = false,
  loading = false,
  onConfirm,
  onCancel,
}: ConfirmDialogProps) {
  return (
    <AppDialog
      open={open}
      onClose={onCancel}
      title={title}
      description={description}
      icon={<CustomIcons name={danger ? 'warning' : 'info'} />}
      tone={danger ? 'danger' : 'default'}
      maxWidth="xs"
      showCloseButton={false}
      loading={loading}
      fullScreenOnMobile={false}
      actions={
        <DialogActionsBar
          onCancel={onCancel}
          cancelLabel={cancelLabel}
          primaryLabel={confirmLabel}
          onPrimary={onConfirm}
          danger={danger}
          loading={loading}
          primaryAutoFocus
        />
      }
    />
  )
}

export default ConfirmDialog
