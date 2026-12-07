import { Controller, type Control, type FieldValues, type Path } from 'react-hook-form'
import TextField, { type TextFieldProps } from '@mui/material/TextField'

export interface FormTextFieldProps<T extends FieldValues>
  extends Omit<TextFieldProps, 'name' | 'value' | 'onChange' | 'error' | 'helperText'> {
  name: Path<T>
  control: Control<T>
  error?: boolean
  helperText?: string
}

function FormTextField<T extends FieldValues>({
  name,
  control,
  error,
  helperText,
  ...rest
}: FormTextFieldProps<T>) {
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
        />
      )}
    />
  )
}

export default FormTextField