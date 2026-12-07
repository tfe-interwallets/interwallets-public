import type { Theme } from '@mui/material/styles';

export const dialogPaperSx = (_tone: string, _loading: boolean) => (theme: Theme) => ({
  borderRadius: { xs: 0, sm: 3 },
  backgroundColor: theme.palette.background.paper,
  backgroundImage: 'none',
});

export const dialogHeaderSx = (_tone: string) => ({
  display: 'flex',
  alignItems: 'center',
  gap: 1.5,
  px: 2.5,
  py: 2,
  backgroundColor: _tone === 'danger' ? 'error.light' : 'primary.light',
});

export const headerTextSx = { flex: 1, minWidth: 0 };
export const titleSx = { fontWeight: 700 };
export const closeButtonSx = { minWidth: 44, minHeight: 44 };
export const iconTileSx = (tone: string) => ({
  width: 40,
  height: 40,
  borderRadius: '50%',
  display: 'grid',
  placeItems: 'center',
  flex: 'none',
  color: tone === 'danger' ? 'error.main' : 'primary.main',
  backgroundColor: 'background.paper',
});
export const contentEnterSx = {};
export const actionsSx = (theme: Theme) => ({
  px: 2.5,
  py: 2,
  gap: 1,
  borderTop: `1px solid ${theme.palette.divider}`,
  flexWrap: 'wrap' as const,
});
export const compactFieldsSx = {};

export function cancelButtonSx(theme: Theme) {
  return {
    px: 2,
    borderRadius: 999,
    fontWeight: 600,
    color: theme.palette.text.secondary,
    border: `1px solid ${theme.palette.divider}`,
  };
}

export function primaryButtonSx(danger: boolean) {
  return (theme: Theme) => ({
    minWidth: 120,
    px: 2.5,
    borderRadius: 999,
    fontWeight: 600,
    ...(danger ? { backgroundColor: theme.palette.error.main } : {}),
  });
}
