import type { ReactNode } from 'react'
import { Controller, type Control, type FieldValues, type Path } from 'react-hook-form'
import {
  FormControl,
  FormHelperText,
  InputLabel,
  Select,
  type SelectProps,
} from '@mui/material'

export interface FormSelectProps<T extends FieldValues>
  extends Omit<SelectProps, 'name' | 'value' | 'onChange' | 'error'> {
  name: Path<T>
  control: Control<T>
  label?: string
  error?: boolean
  helperText?: string
  children: ReactNode
}

function FormSelect<T extends FieldValues>({
  name,
  control,
  label,
  error,
  helperText,
  children,
  ...rest
}: FormSelectProps<T>) {
  return (
    <Controller
      name={name}
      control={control}
      render={({ field }) => (
        <FormControl fullWidth error={error}>
          {label ? <InputLabel>{label}</InputLabel> : null}
          <Select
            {...rest}
            name={field.name}
            value={field.value}
            onChange={field.onChange}
            onBlur={field.onBlur}
            label={label}
          >
            {children}
          </Select>
          {helperText ? <FormHelperText>{helperText}</FormHelperText> : null}
        </FormControl>
      )}
    />
  )
}

export default FormSelect