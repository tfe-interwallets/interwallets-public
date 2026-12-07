import { Chip } from '@mui/material'
import { useId, type FormEvent, type ReactNode } from 'react'
import AppDialog, { type AppDialogProps } from '@/shared/ui/dialog/core/AppDialog'
import DialogActionsBar from '@/shared/ui/dialog/core/DialogActionsBar'
import ConfirmDialog from '@/shared/ui/dialog/composed/ConfirmDialog'
import { useDiscardGuard } from '@/shared/ui/dialog/composed/useDiscardGuard'

interface FormDialogProps
  extends Pick<AppDialogProps, 'open' | 'onClose' | 'title' | 'description' | 'icon' | 'tone' | 'maxWidth'> {
  /** `true` si se está editando un registro existente (chip y etiqueta del botón). */
  isEditing: boolean
  /** Cambios sin guardar: al cerrar se pide confirmación. */
  isDirty: boolean
  isSubmitting: boolean
  /** Normalmente el resultado de `handleSubmit(...)` de react-hook-form. */
  onSubmit: (event: FormEvent<HTMLFormElement>) => Promise<void> | void
  submitLabel?: string
  /**
   * Etiqueta junto al título. Por defecto, chip "Nuevo"/"Edición" según `isEditing`;
   * `false` la oculta y cualquier otro nodo (p. ej. un `<Chip>` propio) la reemplaza.
   */
  badge?: ReactNode
  children: ReactNode
}

/**
 * Modal de alta/edición: `AppDialog` + `<form>` + pie Cancelar/Guardar con carga
 * + confirmación al descartar cambios. Cada modal solo aporta sus campos.
 */
function FormDialog({
  isEditing,
  isDirty,
  isSubmitting,
  onSubmit,
  submitLabel,
  badge,
  onClose,
  children,
  ...dialogProps
}: FormDialogProps) {
  const formId = useId()
  const { requestClose, confirmProps } = useDiscardGuard(isDirty, onClose)
  const defaultBadge = (
    <Chip
      size="small"
      variant="outlined"
      label={isEditing ? 'Edición' : 'Nuevo'}
      color={isEditing ? 'default' : 'primary'}
    />
  )

  return (
    <>
      <AppDialog
        {...dialogProps}
        onClose={requestClose}
        loading={isSubmitting}
        headerExtra={badge === undefined ? defaultBadge : badge}
        actions={
          <DialogActionsBar
            onCancel={requestClose}
            primaryLabel={submitLabel ?? (isEditing ? 'Guardar cambios' : 'Crear')}
            form={formId}
            loading={isSubmitting}
          />
        }
      >
        <form id={formId} onSubmit={(event) => void onSubmit(event)}>
          {children}
        </form>
      </AppDialog>
      <ConfirmDialog {...confirmProps} />
    </>
  )
}

export default FormDialog
