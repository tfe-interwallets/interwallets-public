import { ToggleButton, ToggleButtonGroup } from '@mui/material'

export interface ISegmentedOption<T extends string> {
  value: T
  label: string
}

interface SegmentedControlProps<T extends string> {
  /** Nombre accesible del grupo (ej. "Densidad", "Período"). */
  label: string
  options: readonly ISegmentedOption<T>[]
  /** `null` = ningún segmento elegido (ej. rango de fechas manual). */
  value: T | null
  onChange: (value: T) => void
  /** Ocupa todo el ancho disponible con segmentos iguales (ej. dentro de un popover). */
  fullWidth?: boolean
}

/** Selección única entre pocas opciones (`ToggleButtonGroup` exclusivo de MUI con el estilo de toolbar). */
function SegmentedControl<T extends string>({ label, options, value, onChange, fullWidth = false }: SegmentedControlProps<T>) {
  return (
    <ToggleButtonGroup
      exclusive
      size="small"
      fullWidth={fullWidth}
      aria-label={label}
      value={value}
      // MUI manda `null` al volver a tocar el seleccionado: se ignora para que siempre quede uno elegido.
      onChange={(_event, next: T | null) => {
        if (next !== null) onChange(next)
      }}
      sx={{
        p: 0.5,
        gap: 0.5,
        border: 1,
        borderColor: 'divider',
        borderRadius: 2.5,
        '& .MuiToggleButton-root': { border: 0, borderRadius: 2, px: 1.5, minHeight: 36, textTransform: 'none' },
        '& .Mui-selected': { bgcolor: 'primary.light', color: 'primary.dark', fontWeight: 600 },
      }}
    >
      {options.map((option) => (
        <ToggleButton key={option.value} value={option.value} disableRipple>
          {option.label}
        </ToggleButton>
      ))}
    </ToggleButtonGroup>
  )
}

export default SegmentedControl
