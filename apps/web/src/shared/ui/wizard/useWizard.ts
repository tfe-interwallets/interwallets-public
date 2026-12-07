import { useCallback, useState } from 'react'

export interface UseWizardOptions {
  totalSteps: number
  validateStep?: (index: number) => boolean | Promise<boolean>
  initialStep?: number
}

export interface UseWizardResult {
  activeStep: number
  completed: Set<number>
  next: () => Promise<void>
  back: () => void
  goTo: (index: number) => void
  isFirstStep: boolean
  isLastStep: boolean
}

export function useWizard({
  totalSteps,
  validateStep,
  initialStep = 0,
}: UseWizardOptions): UseWizardResult {
  const [activeStep, setActiveStep] = useState(initialStep)
  const [completed, setCompleted] = useState<Set<number>>(() => new Set())

  const next = useCallback(async () => {
    if (activeStep >= totalSteps - 1) return
    const valido = validateStep ? await validateStep(activeStep) : true
    if (!valido) return
    setCompleted((prev) => {
      const siguiente = new Set(prev)
      siguiente.add(activeStep)
      return siguiente
    })
    setActiveStep((prev) => Math.min(prev + 1, totalSteps - 1))
  }, [activeStep, totalSteps, validateStep])

  const back = useCallback(() => {
    setActiveStep((prev) => Math.max(prev - 1, 0))
  }, [])

  const goTo = useCallback((index: number) => {
    setActiveStep(index)
  }, [])

  return {
    activeStep,
    completed,
    next,
    back,
    goTo,
    isFirstStep: activeStep === 0,
    isLastStep: activeStep === totalSteps - 1,
  }
}