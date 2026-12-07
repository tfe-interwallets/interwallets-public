import { InputAdornment, TextField } from '@mui/material'
import { CustomIcons } from '@/shared/icons'

interface ToolbarSearchFieldProps {
  value: string
  onChange: (value: string) => void
  placeholder: string
}

/** Campo de búsqueda de toolbar (filled, ícono de marca, se estira en modo compacto). */
function ToolbarSearchField({ value, onChange, placeholder }: ToolbarSearchFieldProps) {
  return (
    <TextField
      size="small"
      value={value}
      onChange={(event) => onChange(event.target.value)}
      placeholder={placeholder}
      sx={{ minWidth: { xs: '100%', sm: 240 }, '& .MuiOutlinedInput-root': { borderRadius: 999 } }}
      slotProps={{
        htmlInput: { 'aria-label': placeholder },
        input: {
          startAdornment: (
            <InputAdornment position="start">
              <CustomIcons name="search" />
            </InputAdornment>
          ),
        },
      }}
    />
  )
}

export default ToolbarSearchField
