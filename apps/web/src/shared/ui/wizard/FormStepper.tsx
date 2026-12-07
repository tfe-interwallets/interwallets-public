import { CustomIcons } from '@/shared/icons'
import {
  Box,
  Button,
  CircularProgress,
  Step,
  StepLabel,
  Stepper,
  useTheme,
  type StepIconProps,
} from '@mui/material'

export interface FormStepperProps {
  steps: string[]
  activeStep: number
  completed?: Set<number>
  onStepClick?: (index: number) => void
}

function FormStepper({ steps, activeStep, completed, onStepClick }: FormStepperProps) {
  const theme = useTheme()
  const nonLinear = Boolean(onStepClick)

  function StepIcon({ active, completed: isDone, icon }: StepIconProps) {
    return (
      <Box
        sx={{
          width: 28,
          height: 28,
          borderRadius: '50%',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          bgcolor: active
            ? theme.palette.primary.main
            : isDone
              ? theme.palette.primary.main
              : 'divider',
          color: active
            ? theme.palette.primary.contrastText
            : isDone
              ? theme.palette.primary.contrastText
              : 'text.secondary',
          fontSize: 14,
          fontWeight: 600,
        }}
      >
        {isDone ? <CustomIcons name="check" sx={{ fontSize: 16 }} /> : icon}
      </Box>
    )
  }

  return (
    <Stepper activeStep={activeStep} nonLinear={nonLinear} sx={{ mb: 3 }}>
      {steps.map((label, index) => {
        const isDone = nonLinear ? (completed?.has(index) ?? false) : index < activeStep
        return (
          <Step
            key={label}
            completed={isDone}
            onClick={onStepClick ? () => onStepClick(index) : undefined}
            sx={onStepClick ? { cursor: 'pointer' } : undefined}
          >
            <StepLabel
              slots={{ stepIcon: StepIcon }}
              slotProps={{
                label: {
                  sx: {
                    fontWeight: index === activeStep ? 600 : 400,
                    color: index === activeStep ? 'text.primary' : 'text.secondary',
                  },
                },
              }}
            >
              {label}
            </StepLabel>
          </Step>
        )
      })}
    </Stepper>
  )
}

export interface FormStepperActionsProps {
  activeStep: number
  onBack: () => void
  onNext: () => void
  nextLabel?: string
  loading?: boolean
}

function FormStepperActions({
  activeStep,
  onBack,
  onNext,
  nextLabel,
  loading,
}: FormStepperActionsProps) {
  return (
    <Box
      sx={{
        display: 'flex',
        justifyContent: 'space-between',
        alignItems: 'center',
      }}
    >
      <Button
        variant="outlined"
        size="large"
        disabled={activeStep === 0}
        startIcon={<CustomIcons name="arrowBack" fontSize="small" />}
        onClick={onBack}
      >
        Atrás
      </Button>
      <Button
        variant="contained"
        size="large"
        disabled={loading}
        onClick={onNext}
        startIcon={loading ? <CircularProgress size={18} color="inherit" /> : null}
      >
        {nextLabel ?? 'Siguiente'}
      </Button>
    </Box>
  )
}

export default FormStepper
export { FormStepperActions }
