import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router';

import { useAuth } from '../services/useAuth';
import { loginAccount } from '../services/authService';
import { ApiError } from '../services/api/client';

function LoginPage() {
  const navigate = useNavigate();
  const { login } = useAuth();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');

  const [errors, setErrors] = useState<Record<string, string>>({});
  const [statusMessage, setStatusMessage] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    const validationErrors: Record<string, string> = {};
    const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

    if (!email.trim()) {
      validationErrors.email = 'Моля, въведи имейл адрес.';
    } else if (!emailPattern.test(email.trim())) {
      validationErrors.email = 'Моля, въведи валиден имейл адрес.';
    }

    if (!password) {
      validationErrors.password = 'Моля, въведи паролата си.';
    }

    setErrors(validationErrors);
    setStatusMessage('');

    if (Object.keys(validationErrors).length > 0) {
      return;
    }

    setIsSubmitting(true);

    try {
      const response = await loginAccount({
        email: email.trim(),
        password,
      });

      login(response);

      const destination =
        response.account.role === 'OWNER'
          ? '/owner'
          : response.account.role === 'ADMIN'
            ? '/admin'
            : '/';

      navigate(destination, { replace: true });
    } catch (error) {
      if (error instanceof ApiError) {
        if (error.code === 'INVALID_CREDENTIALS') {
          setStatusMessage('Невалиден имейл адрес или парола.');
        } else {
          setStatusMessage(error.message);
        }
      } else {
        setStatusMessage(
          'Не успяхме да се свържем със сървъра. Провери дали backend приложението работи.',
        );
      }
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <section className="placeholder-page auth-page auth-page--form">
      <div className="auth-intro">
        <span className="eyebrow">РАДВАМЕ СЕ ДА ТЕ ВИДИМ ОТНОВО</span>

        <h1>Добре дошъл обратно!</h1>

        <p>
          Влез в своя SportSpot профил и продължи да организираш
          спортните си активности.
        </p>
      </div>

      <div className="auth-form-card">
        <div className="auth-card-heading">
          <h2>Вход в SportSpot</h2>
          <p>Въведи данните, с които си регистриран.</p>
        </div>

        <form className="auth-form" onSubmit={handleSubmit} noValidate>
          <div className="form-field">
            <label htmlFor="email">Имейл адрес</label>

            <input
              id="email"
              name="email"
              type="email"
              autoComplete="email"
              placeholder="name@example.com"
              value={email}
              onChange={(event) => {
                setEmail(event.target.value);
                setErrors((current) => ({ ...current, email: '' }));
                setStatusMessage('');
              }}
              required
              aria-invalid={Boolean(errors.email)}
              aria-describedby="email-error"
            />

            {errors.email && (
              <span className="form-error" id="email-error">
                {errors.email}
              </span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="password">Парола</label>

            <input
              id="password"
              name="password"
              type="password"
              autoComplete="current-password"
              placeholder="Въведи паролата си"
              value={password}
              onChange={(event) => {
                setPassword(event.target.value);
                setErrors((current) => ({ ...current, password: '' }));
                setStatusMessage('');
              }}
              required
              aria-invalid={Boolean(errors.password)}
              aria-describedby="password-error"
            />

            {errors.password && (
              <span className="form-error" id="password-error">
                {errors.password}
              </span>
            )}
          </div>

          {statusMessage && (
            <p className="form-message" role="alert">
              {statusMessage}
            </p>
          )}

          <button
            type="submit"
            className="auth-submit-button"
            disabled={isSubmitting}
          >
            {isSubmitting ? 'Влизане...' : 'Вход'}
            {!isSubmitting && <span aria-hidden="true">→</span>}
          </button>
        </form>

        <p className="auth-switch">
          Все още нямаш профил? <Link to="/register">Регистрирай се</Link>
        </p>
      </div>
    </section>
  );
}

export default LoginPage;