import ArrowBack from '@mui/icons-material/ArrowBack';
import Check from '@mui/icons-material/Check';
import Close from '@mui/icons-material/Close';
import InfoOutlined from '@mui/icons-material/InfoOutlined';
import Search from '@mui/icons-material/Search';
import WarningAmberOutlined from '@mui/icons-material/WarningAmberOutlined';
import VisibilityOutlined from '@mui/icons-material/VisibilityOutlined';
import VisibilityOffOutlined from '@mui/icons-material/VisibilityOffOutlined';

export const icons = {
  arrowBack: ArrowBack,
  check: Check,
  close: Close,
  info: InfoOutlined,
  search: Search,
  warning: WarningAmberOutlined,
  visibility: VisibilityOutlined,
  visibilityOff: VisibilityOffOutlined,
} as const;

export type IconName = keyof typeof icons;
