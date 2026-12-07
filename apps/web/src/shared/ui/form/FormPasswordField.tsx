import { useState } from 'react'
import { Controller, type Control, type FieldValues, type Path } from 'react-hook-form'
import IconButton from '@mui/material/IconButton'
import InputAdornment from '@mui/material/InputAdornment'
import TextField, { type TextFieldProps } from '@mui/material/TextField'
import { CustomIcons } from '@/shared/icons'

export interface FormPasswordFieldProps<T extends FieldValues>
  extends Omit<TextFieldProps, 'name' | 'value' | 'onChange' | 'error' | 'helperText' | 'type'> {
  name: Path<T>
  control: Control<T>
  error?: boolean
  helperText?: string
}

function FormPasswordField<T extends FieldValues>({
  name,
  control,
  error,
  helperText,
  slotProps,
  ...rest
}: FormPasswordFieldProps<T>) {
  const [visible, setVisible] = useState(false)
  const inputSlot = typeof slotProps?.input === 'function' ? undefined : slotProps?.input

  return (
    <Controller
      name={name}
      control={control}
      render={({ field }) => (
        <TextField
          {...rest}
          name={field.name}
          value={field.value}
          onChange={field.onChange}
          onBlur={field.onBlur}
          error={error}
          helperText={helperText}
          type={visible ? 'text' : 'password'}
          slotProps={{
            ...slotProps,
            input: {
              ...inputSlot,
              endAdornment: (
                <InputAdornment position="end">
                  <IconButton
                    type="button"
                    edge="end"
                    aria-label={visible ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                    onMouseDown={(event) => event.preventDefault()}
                    onClick={() => setVisible((current) => !current)}
                  >
                    <CustomIcons
                      name={visible ? 'visibilityOff' : 'visibility'}
                      sx={{ fontSize: 20, color: 'text.secondary' }}
                    />
                  </IconButton>
                </InputAdornment>
              ),
            },
          }}
        />
      )}
    />
  )
}

export default FormPasswordField
