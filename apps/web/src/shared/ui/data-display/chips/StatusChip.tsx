import { Chip, type ChipProps } from '@mui/material'

export interface StatusChipConfig {
  label: string
  color: ChipProps['color']
}

interface StatusChipProps<T extends string> {
  value: T
  config: Record<T, StatusChipConfig>
}

function StatusChip<T extends string>({ value, config }: StatusChipProps<T>) {
  const entry = config[value] ?? { label: value, color: 'default' as ChipProps['color'] }
  return (
    <Chip
      size="small"
      variant="outlined"
      color={entry.color}
      label={entry.label}
    />
  )
}

export default StatusChip
