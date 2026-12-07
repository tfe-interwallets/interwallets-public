import { createTheme } from '@mui/material/styles';

/** MUI theme aligned with the design tokens in tokens.css. */
export const muiTheme = createTheme({
  palette: {
    mode: 'light',
    // MUI transforms palette colors with its color utilities; CSS var() values
    // aren't accepted here. Keep these concrete values in sync with tokens.css.
    primary: { main: '#0f6b3f', dark: '#0a4f2e', light: '#e2f2e8', contrastText: '#ffffff' },
    success: { main: '#1b7a43', light: '#dff1e5' },
    warning: { main: '#8a5300', light: '#fcefd2' },
    error: { main: '#a8271e', light: '#fbe4e1' },
    info: { main: '#1f4f9c', light: '#e0eaf8' },
    text: { primary: '#122018', secondary: '#5a6b61' },
    background: { default: '#f3f7f4', paper: '#ffffff' },
    divider: '#d8e3dc',
  },
  typography: {
    fontFamily: '"Instrument Sans", system-ui, -apple-system, "Segoe UI", sans-serif',
    h1: { fontFamily: '"Newsreader", Georgia, serif', fontWeight: 600 },
    h2: { fontFamily: '"Newsreader", Georgia, serif', fontWeight: 600 },
    h3: { fontFamily: '"Newsreader", Georgia, serif', fontWeight: 600 },
    button: { textTransform: 'none', fontWeight: 600 },
  },
  shape: { borderRadius: 12 },
  components: {
    MuiButton: {
      styleOverrides: {
        root: { minHeight: 44, borderRadius: 999, paddingInline: 18 },
      },
      variants: [
        {
          props: { variant: 'contained', color: 'primary' },
          style: { boxShadow: '0 6px 14px color-mix(in srgb, var(--brand) 25%, transparent)' },
        },
      ],
    },
    MuiTextField: { defaultProps: { fullWidth: true, size: 'small' } },
    MuiDialog: {
      styleOverrides: {
        paper: { borderRadius: 26, backgroundImage: 'none' },
      },
    },
    MuiChip: { styleOverrides: { root: { fontWeight: 600 } } },
  },
});
