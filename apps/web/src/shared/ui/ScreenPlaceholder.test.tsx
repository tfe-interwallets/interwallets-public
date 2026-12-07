import { describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import { ScreenPlaceholder } from './ScreenPlaceholder';

describe('ScreenPlaceholder', () => {
  it('renders the design id, title and path', () => {
    render(<ScreenPlaceholder id="P-01" title="Login" path="/login" />);

    expect(screen.getByText('P-01')).toBeInTheDocument();
    expect(screen.getByRole('heading', { level: 1, name: 'Login' })).toBeInTheDocument();
    expect(screen.getByText('/login')).toBeInTheDocument();
  });
});
