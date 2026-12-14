import type {
  LoginResponse,
  StoredAuthSession,
} from '../types/auth';

const AUTH_SESSION_KEY = 'sportspot.auth-session';

/**
 * Проверява дали подадените данни представляват валидна сесия.
 */
function isStoredAuthSession(
  value: unknown,
): value is StoredAuthSession {
  if (!value || typeof value !== 'object') {
    return false;
  }

  const session = value as Partial<StoredAuthSession>;

  return (
    typeof session.accessToken === 'string' &&
    session.accessToken.length > 0 &&
    session.tokenType === 'Bearer' &&
    typeof session.expiresIn === 'number' &&
    typeof session.expiresAt === 'number' &&
    typeof session.account?.id === 'string' &&
    typeof session.account?.email === 'string' &&
    typeof session.account?.displayName === 'string' &&
    ['PLAYER', 'OWNER', 'ADMIN'].includes(session.account?.role ?? '')
  );
}

/**
 * Запазва получената при вход сесия.
 */
export function saveAuthSession(
  response: LoginResponse,
): StoredAuthSession {
  if (!response.accessToken || response.expiresIn <= 0) {
    throw new Error('Backend върна невалидна сесия.');
  }

  const session: StoredAuthSession = {
    ...response,
    expiresAt: Date.now() + response.expiresIn * 1000,
  };

  window.sessionStorage.setItem(
    AUTH_SESSION_KEY,
    JSON.stringify(session),
  );

  return session;
}

/**
 * Възстановява сесията, ако токенът все още е валиден.
 */
export function getAuthSession(): StoredAuthSession | null {
  try {
    const savedSession = window.sessionStorage.getItem(
      AUTH_SESSION_KEY,
    );

    if (!savedSession) {
      return null;
    }

    const parsed: unknown = JSON.parse(savedSession);

    if (
      !isStoredAuthSession(parsed) ||
      parsed.expiresAt <= Date.now()
    ) {
      clearAuthSession();
      return null;
    }

    return parsed;
  } catch {
    clearAuthSession();
    return null;
  }
}

/**
 * Изтрива текущата потребителска сесия.
 */
export function clearAuthSession(): void {
  try {
    window.sessionStorage.removeItem(AUTH_SESSION_KEY);
  } catch {
    // Няма какво допълнително да се прави при недостъпно хранилище.
  }
}