import { createContext } from 'react';

import type {
  Account,
  LoginResponse,
  StoredAuthSession,
} from '../types/auth';

export interface AuthContextValue {
  session: StoredAuthSession | null;
  account: Account | null;
  isAuthenticated: boolean;
  login: (response: LoginResponse) => void;
  logout: () => void;
}

export const AuthContext = createContext<
  AuthContextValue | undefined
>(undefined);