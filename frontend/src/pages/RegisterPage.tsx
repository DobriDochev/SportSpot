import { useState, type FormEvent } from 'react';
import { Link } from 'react-router';

import { registerAccount } from '../services/authService';
import { ApiError } from '../services/api/client';

function RegisterPage() {
  const [displayName, setDisplayName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');

  const [errors, setErrors] = useState<Record<string, string>>({});
  const [statusMessage, setStatusMessage] = useState('');
  const [isSuccess, setIsSuccess] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    const validationErrors: Record<string, string> = {};
    const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    const passwordBytes = new TextEncoder().encode(password).length;

    if (!displayName.trim()) {
      validationErrors.displayName = 'Моля, въведи своето име.';
    } else if (displayName.trim().length > 150) {
      validationErrors.displayName =
        'Името може да съдържа най-много 150 символа.';
    }

    if (!email.trim()) {
      validationErrors.email = 'Моля, въведи имейл адрес.';
    } else if (!emailPattern.test(email.trim())) {
      validationErrors.email = 'Моля, въведи валиден имейл адрес.';
    } else if (email.trim().length > 255) {
      validationErrors.email =
        'Имейл адресът може да съдържа най-много 255 символа.';
    }

    if (password.length < 8) {
      validationErrors.password =
        'Паролата трябва да съдържа поне 8 символа.';
    } else if (password.length > 72 || passwordBytes > 72) {
      validationErrors.password =
        'Паролата може да заема най-много 72 байта в UTF-8.';
    }

    if (password !== confirmPassword) {
      validationErrors.confirmPassword =
        'Двете пароли не съвпадат.';
    }

    setErrors(validationErrors);
    setStatusMessage('');
    setIsSuccess(false);

    if (Object.keys(validationErrors).length > 0) {
      return;
    }

    setIsSubmitting(true);

    try {
      await registerAccount({
        displayName: displayName.trim(),
        email: email.trim(),
        password,
      });

      setIsSuccess(true);
      setStatusMessage(
        'Регистрацията е успешна! Вече можеш да влезеш в своя профил.',
      );

      setPassword('');
      setConfirmPassword('');
    } catch (error) {
      if (error instanceof ApiError) {
        if (error.code === 'EMAIL_ALREADY_REGISTERED') {
          setStatusMessage(
            'Този имейл вече е регистриран. Опитай с друг или влез в профила си.',
          );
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
        <span className="eyebrow">СТАНИ ЧАСТ ОТ ОБЩНОСТТА</span>

        <h1>Създай своя профил</h1>

        <p>
          Присъедини се към SportSpot и открий нови възможности
          за спорт и активен начин на живот.
        </p>
      </div>

      <div className="auth-form-card">
        <div className="auth-card-heading">
          <h2>Регистрация</h2>
          <p>Попълни данните си, за да създадеш профил.</p>
        </div>

        <form className="auth-form" onSubmit={handleSubmit} noValidate>
          <div className="form-field">
            <label htmlFor="displayName">Име и фамилия</label>

            <input
              id="displayName"
              name="displayName"
              type="text"
              autoComplete="name"
              placeholder="Например: Иван Иванов"
              value={displayName}
              onChange={(event) => {
                setDisplayName(event.target.value);
                setErrors((current) => ({
                  ...current,
                  displayName: '',
                }));
                setStatusMessage('');
                setIsSuccess(false);
              }}
              required
              maxLength={150}
              aria-invalid={Boolean(errors.displayName)}
              aria-describedby="displayName-error"
            />

            {errors.displayName && (
              <span className="form-error" id="displayName-error">
                {errors.displayName}
              </span>
            )}
          </div>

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
                setErrors((current) => ({
                  ...current,
                  email: '',
                }));
                setStatusMessage('');
                setIsSuccess(false);
              }}
              required
              maxLength={255}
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
              autoComplete="new-password"
              placeholder="Минимум 8 символа"
              value={password}
              onChange={(event) => {
                setPassword(event.target.value);
                setErrors((current) => ({
                  ...current,
                  password: '',
                }));
                setStatusMessage('');
                setIsSuccess(false);
              }}
              required
              minLength={8}
              aria-invalid={Boolean(errors.password)}
              aria-describedby="password-error"
            />

            {errors.password && (
              <span className="form-error" id="password-error">
                {errors.password}
              </span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="confirmPassword">Потвърди паролата</label>

            <input
              id="confirmPassword"
              name="confirmPassword"
              type="password"
              autoComplete="new-password"
              placeholder="Въведи паролата отново"
              value={confirmPassword}
              onChange={(event) => {
                setConfirmPassword(event.target.value);
                setErrors((current) => ({
                  ...current,
                  confirmPassword: '',
                }));
                setStatusMessage('');
                setIsSuccess(false);
              }}
              required
              aria-invalid={Boolean(errors.confirmPassword)}
              aria-describedby="confirmPassword-error"
            />

            {errors.confirmPassword && (
              <span className="form-error" id="confirmPassword-error">
                {errors.confirmPassword}
              </span>
            )}
          </div>

          {statusMessage && (
            <p
              className="form-message"
              role={isSuccess ? 'status' : 'alert'}
            >
              {statusMessage}
            </p>
          )}

          {isSuccess ? (
            <Link to="/login" className="auth-submit-button">
              Към входа
              <span aria-hidden="true">→</span>
            </Link>
          ) : (
            <button
              type="submit"
              className="auth-submit-button"
              disabled={isSubmitting}
            >
              {isSubmitting ? 'Регистриране...' : 'Създай профил'}
              {!isSubmitting && (
                <span aria-hidden="true">→</span>
              )}
            </button>
          )}
        </form>

        <p className="auth-switch">
          Вече имаш профил? <Link to="/login">Влез тук</Link>
        </p>
      </div>
    </section>
  );
}

export default RegisterPage;