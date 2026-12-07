import { Box, Dialog, DialogActions, DialogContent, DialogTitle, IconButton, Typography, useMediaQuery } from '@mui/material'
import { useTheme } from '@mui/material/styles'
import { useId, type ReactNode } from 'react'
import { CustomIcons } from '@/shared/icons'
import {
  actionsSx,
  closeButtonSx,
  compactFieldsSx,
  contentEnterSx,
  dialogHeaderSx,
  dialogPaperSx,
  headerTextSx,
  iconTileSx,
  titleSx,
} from '@/shared/ui/dialog/core/dialogStyles'
import type { DialogCloseReason, DialogSizeEnum, DialogToneEnum } from '@/shared/ui/dialog/core/types'

export interface AppDialogProps {
  open: boolean
  onClose: () => void
  title?: ReactNode
  /** Texto contextual bajo el título. */
  description?: ReactNode
  icon?: ReactNode
  /** Chips de estado o etiquetas junto al título. */
  headerExtra?: ReactNode
  /** Color del tile del icono y de la barra de carga. */
  tone?: DialogToneEnum
  children?: ReactNode
  /** Pie de acciones (opcional). Ver `DialogActionsBar`. */
  actions?: ReactNode
  maxWidth?: DialogSizeEnum
  fullWidth?: boolean
  showCloseButton?: boolean
  /** Operación en curso: bloquea cualquier cierre y muestra una barra de progreso. */
  loading?: boolean
  disableBackdropClose?: boolean
  disableEscapeClose?: boolean
  /** Pantalla completa en mobile (por defecto `true`). */
  fullScreenOnMobile?: boolean
}

/**
 * Base visual y de comportamiento de todos los modales de la app.
 * Header (icono, título, descripción, extra, cierre) · contenido con scroll interno · pie opcional.
 */
function AppDialog({
  open,
  onClose,
  title,
  description,
  icon,
  headerExtra,
  tone = 'default',
  children,
  actions,
  maxWidth = 'sm',
  fullWidth = true,
  showCloseButton = true,
  loading = false,
  disableBackdropClose = false,
  disableEscapeClose = false,
  fullScreenOnMobile = true,
}: AppDialogProps) {
  const theme = useTheme()
  const isMobile = useMediaQuery(theme.breakpoints.down('sm'))
  const titleId = useId()
  const descriptionId = useId()
  const hasHeader = Boolean(title || description || icon || headerExtra || showCloseButton)

  const requestClose = (reason: DialogCloseReason) => {
    if (loading) return
    if (reason === 'backdropClick' && disableBackdropClose) return
    if (reason === 'escapeKeyDown' && disableEscapeClose) return
    onClose()
  }

  return (
    <Dialog
      open={open}
      onClose={(_event, reason) => requestClose(reason)}
      maxWidth={maxWidth}
      fullWidth={fullWidth}
      fullScreen={fullScreenOnMobile && isMobile}
      scroll="paper"
      aria-labelledby={title ? titleId : undefined}
      aria-describedby={description ? descriptionId : undefined}
      aria-busy={loading || undefined}
      slotProps={{ paper: { sx: dialogPaperSx(tone, loading) } }}
    >
      {hasHeader ? (
        <DialogTitle component="div" sx={dialogHeaderSx(tone)}>
          {icon ? <Box sx={iconTileSx(tone)}>{icon}</Box> : null}

          <Box sx={headerTextSx}>
            <Box sx={{ display: 'flex', alignItems: 'center', flexWrap: 'wrap', gap: 1 }}>
              {title ? (
                <Typography id={titleId} variant="h6" component="h2" sx={titleSx}>
                  {title}
                </Typography>
              ) : null}
              {headerExtra}
            </Box>
            {description ? (
              <Typography id={descriptionId} variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                {description}
              </Typography>
            ) : null}
          </Box>

          {showCloseButton ? (
            <IconButton
              aria-label="Cerrar"
              onClick={() => requestClose('closeButton')}
              disabled={loading}
              sx={closeButtonSx}
            >
              <CustomIcons name="close" fontSize="small" />
            </IconButton>
          ) : null}
        </DialogTitle>
      ) : null}

      <DialogContent
        sx={[
          compactFieldsSx,
          {
            position: 'relative',
            px: 3,
            pb: children ? 3 : 0,
            // MUI anula el padding superior cuando sigue a un DialogTitle; '&&' gana especificidad.
            '&&': { pt: children ? 3 : 0 },
          },
        ]}
      >
        <Box sx={contentEnterSx}>{children}</Box>
      </DialogContent>

      {actions ? <DialogActions sx={actionsSx}>{actions}</DialogActions> : null}
    </Dialog>
  )
}

export default AppDialog
