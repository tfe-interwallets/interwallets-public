import type { SvgIconProps } from '@mui/material'
import { icons, type IconName } from './registry'

interface CustomIconsProps extends SvgIconProps {
  name: IconName
}

/** `data-icon` expone el nombre del registro (también en producción) para ajustes de estilo por ícono. */
function CustomIcons({ name, ...props }: CustomIconsProps) {
  const Icon = icons[name]
  return <Icon data-icon={name} {...props} />
}

export default CustomIcons
