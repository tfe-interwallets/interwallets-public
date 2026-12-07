import { Box, Button, Typography } from '@mui/material'
import type { ReactNode } from 'react'
import { cancelButtonSx, primaryButtonSx } from '@/shared/ui/dialog/core/dialogStyles'

interface DialogActionsBarProps {
  onCancel?: () => void
  cancelLabel?: string
  primaryLabel: string
  /** Si se indica `form`, el botón principal hace submit de ese formulario. */
  form?: string
  onPrimary?: () => void
  loading?: boolean
  disabled?: boolean
  danger?: boolean
  primaryAutoFocus?: boolean
  /** Acciones secundarias, alineadas a la izquierda (p. ej. "Eliminar"). */
  secondary?: ReactNode
  /** Mensaje de validación/estado junto a los botones. */
  message?: ReactNode
  messageTone?: 'neutral' | 'error'
}

function DialogActionsBar({
  onCancel,
  cancelLabel = 'Cancelar',
  primaryLabel,
  form,
  onPrimary,
  loading = false,
  disabled = false,
  danger = false,
  primaryAutoFocus = false,
  secondary,
  message,
  messageTone = 'neutral',
}: DialogActionsBarProps) {
  return (
    <Box
      sx={{
        display: 'flex',
        alignItems: 'center',
        flexWrap: 'wrap',
        gap: 1,
        width: '100%',
      }}
    >
      {secondary}
      {message ? (
        <Typography
          variant="caption"
          role={messageTone === 'error' ? 'alert' : undefined}
          color={messageTone === 'error' ? 'error' : 'text.secondary'}
          sx={{ flex: 1, minWidth: 160 }}
        >
          {message}
        </Typography>
      ) : null}
      <Box sx={{ display: 'flex', gap: 1, ml: 'auto' }}>
        {onCancel ? (
          <Button onClick={onCancel} color="inherit" disabled={loading} sx={cancelButtonSx}>
            {cancelLabel}
          </Button>
        ) : null}
        <Button
          variant="contained"
          color={danger ? 'error' : 'primary'}
          type={form ? 'submit' : 'button'}
          form={form}
          onClick={onPrimary}
          loading={loading}
          loadingPosition="start"
          disabled={disabled}
          autoFocus={primaryAutoFocus}
          sx={primaryButtonSx(danger)}
        >
          {primaryLabel}
        </Button>
      </Box>
    </Box>
  )
}

export default DialogActionsBar
