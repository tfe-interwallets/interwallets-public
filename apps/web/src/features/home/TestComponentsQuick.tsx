'use client'

import { useState, type ReactNode } from 'react'
import { useForm } from 'react-hook-form'
import { Box, Button, Card, CardContent, Divider, MenuItem, Stack, Typography } from '@mui/material'
import {
  AppDialog,
  ConfirmDialog,
  DialogActionsBar,
  FormDialog,
  FormPasswordField,
  FormSelect,
  FormStepper,
  FormStepperActions,
  FormTextField,
  ScreenPlaceholder,
  SegmentedControl,
  StatusChip,
  ToastItem,
  ToolbarSearchField,
  useToast,
  useWizard,
} from '@/shared/ui'
import type { Toast } from '@/shared/ui'

interface QuickFormValues {
  name: string
  currency: string
  password: string
}

const statusConfig = {
  active: { label: 'Activo', color: 'success' as const },
  pending: { label: 'Pendiente', color: 'warning' as const },
}

export default function TestComponentsQuick() {
  const [search, setSearch] = useState('')
  const [period, setPeriod] = useState<'Hoy' | 'Semana'>('Hoy')
  const [dialog, setDialog] = useState<'app' | 'confirm' | 'form' | null>(null)
  const [toastVisible, setToastVisible] = useState(true)
  const toast = useToast()
  const form = useForm<QuickFormValues>({
    defaultValues: { name: 'Cuenta de prueba', currency: 'ARS', password: 'demo1234' },
  })
  const wizard = useWizard({ totalSteps: 3 })
  const toastExample: Toast = {
    id: 0,
    severity: 'info',
    title: 'ToastItem',
    message: 'Ejemplo visual del componente de toast.',
    duration: 60_000,
  }

  const notify = (severity: 'success' | 'info' | 'warning' | 'error') => {
    toast[severity](`Notificación de prueba: ${severity}.`)
  }

  return (
    <Stack spacing={3} sx={{ maxWidth: 900, mx: 'auto', p: { xs: 2, md: 4 } }}>
      <Box>
        <Typography variant="h4" component="h1" gutterBottom>
          TestComponentsQuick
        </Typography>
        <Typography color="text.secondary">
          Galería lineal para probar los componentes compartidos.
        </Typography>
      </Box>

      <Section title="Básicos">
        <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
          <Button variant="contained" onClick={() => notify('success')}>Button</Button>
          <Button variant="outlined" onClick={() => notify('info')}>Button outlined</Button>
        </Stack>
        <Card variant="outlined">
          <CardContent>
            <Typography variant="subtitle1">Card</Typography>
            <Typography color="text.secondary">Contenido simple de muestra.</Typography>
          </CardContent>
        </Card>
        <ScreenPlaceholder id="demo" title="ScreenPlaceholder" path="/ejemplo" />
      </Section>

      <Section title="Formularios">
        <FormTextField control={form.control} name="name" label="FormTextField" fullWidth />
        <FormSelect control={form.control} name="currency" label="FormSelect">
          <MenuItem value="ARS">ARS</MenuItem>
          <MenuItem value="USD">USD</MenuItem>
        </FormSelect>
        <FormPasswordField control={form.control} name="password" label="FormPasswordField" fullWidth />
      </Section>

      <Section title="Barra y datos">
        <ToolbarSearchField value={search} onChange={setSearch} placeholder="ToolbarSearchField" />
        <SegmentedControl
          label="Período de prueba"
          options={[{ value: 'Hoy', label: 'Hoy' }, { value: 'Semana', label: 'Semana' }]}
          value={period}
          onChange={setPeriod}
        />
        <Stack direction="row" spacing={1}>
          <StatusChip value="active" config={statusConfig} />
          <StatusChip value="pending" config={statusConfig} />
        </Stack>
      </Section>

      <Section title="Stepper">
        <FormStepper steps={['Paso uno', 'Paso dos', 'Paso tres']} activeStep={wizard.activeStep} completed={wizard.completed} />
        <Typography color="text.secondary">Paso actual: {wizard.activeStep + 1}</Typography>
        <FormStepperActions activeStep={wizard.activeStep} onBack={wizard.back} onNext={() => void wizard.next()} />
      </Section>

      <Section title="Diálogos">
        <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
          <Button onClick={() => setDialog('app')}>Abrir AppDialog</Button>
          <Button onClick={() => setDialog('confirm')}>Abrir ConfirmDialog</Button>
          <Button onClick={() => setDialog('form')}>Abrir FormDialog</Button>
        </Stack>
        <DialogActionsBar
          onCancel={() => notify('info')}
          primaryLabel="DialogActionsBar"
          onPrimary={() => notify('success')}
        />
        <AppDialog
          open={dialog === 'app'}
          onClose={() => setDialog(null)}
          title="AppDialog"
          description="Diálogo base para la prueba."
          actions={<Button onClick={() => setDialog(null)}>Cerrar</Button>}
        >
          <Typography>Contenido de ejemplo.</Typography>
        </AppDialog>
        <ConfirmDialog
          open={dialog === 'confirm'}
          title="ConfirmDialog"
          description="¿Querés confirmar esta acción de prueba?"
          onConfirm={() => { setDialog(null); notify('success') }}
          onCancel={() => setDialog(null)}
        />
        <FormDialog
          open={dialog === 'form'}
          onClose={() => setDialog(null)}
          title="FormDialog"
          description="Formulario de prueba."
          isEditing={false}
          isDirty={form.formState.isDirty}
          isSubmitting={false}
          onSubmit={(event) => { event.preventDefault(); setDialog(null); notify('success') }}
        >
          <FormTextField control={form.control} name="name" label="Nombre de prueba" fullWidth />
        </FormDialog>
      </Section>

      <Section title="Notificaciones">
        <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
          {(['success', 'info', 'warning', 'error'] as const).map((severity) => (
            <Button key={severity} variant="outlined" color={severity} onClick={() => notify(severity)}>
              Toast {severity}
            </Button>
          ))}
        </Stack>
        {toastVisible ? <ToastItem toast={toastExample} onClose={() => setToastVisible(false)} /> : (
          <Button onClick={() => setToastVisible(true)}>Mostrar ejemplo ToastItem</Button>
        )}
      </Section>
    </Stack>
  )
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <Box component="section" aria-label={title}>
      <Typography variant="h6" component="h2" gutterBottom>{title}</Typography>
      <Stack spacing={2}>
        {children}
      </Stack>
      <Divider sx={{ mt: 3 }} />
    </Box>
  )
}

