import { useContext } from 'react';

import { AuthContext } from './authContext';

export function useAuth() {
  const context = useContext(AuthContext);

  if (!context) {
    throw new Error(
      'useAuth трябва да се използва вътре в AuthProvider.',
    );
  }

  return context;
}