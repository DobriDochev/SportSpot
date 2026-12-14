export type UserRole = 'PLAYER' | 'OWNER' | 'ADMIN';

export interface Account {
  id: string;
  email: string;
  displayName: string;
  role: UserRole;
}

export interface RegisterRequest {
  email: string;
  password: string;
  displayName: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  account: Account;
}

export interface StoredAuthSession extends LoginResponse {
  expiresAt: number;
}

export interface ApiErrorResponse {
  status: number;
  code: string;
  message: string;
  details: unknown | null;
}