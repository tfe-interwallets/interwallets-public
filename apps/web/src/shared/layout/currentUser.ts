export interface CurrentUser {
  name: string;
  role: string;
  initials: string;
}

// TODO: reemplazar por la sesión real cuando exista el estado de autenticación.
export const currentUser: CurrentUser = {
  name: 'Lucía Fernández',
  role: 'Usuario',
  initials: 'LF',
};
