import { useState, type FormEvent } from 'react';
import { Link } from 'react-router';

function RegisterPage() {
  const [displayName, setDisplayName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');

  const [errors, setErrors] = useState<Record<string, string>>({});
  const [statusMessage, setStatusMessage] = useState('');

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    const validationErrors: Record<string, string> = {};
    const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

    if (!displayName.trim()) {
      validationErrors.displayName = 'Моля, въведи своето име.';
    }

    if (!email.trim()) {
      validationErrors.email = 'Моля, въведи имейл адрес.';
    } else if (!emailPattern.test(email.trim())) {
      validationErrors.email =
        'Моля, въведи валиден имейл адрес. Например: name@example.com';
    }

    if (password.length < 8) {
      validationErrors.password =
        'Паролата трябва да съдържа поне 8 символа.';
    }

    if (password !== confirmPassword) {
      validationErrors.confirmPassword =
        'Двете пароли не съвпадат.';
    }

    setErrors(validationErrors);
    setStatusMessage('');

    if (Object.keys(validationErrors).length > 0) {
      return;
    }

    setStatusMessage(
      'Данните са валидни. Изпращането на регистрацията ще бъде активирано при свързването с backend API.',
    );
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
                setErrors((current) => ({ ...current, displayName: '' }));
                setStatusMessage('');
              }}
              required
              maxLength={100}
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
              autoComplete="new-password"
              placeholder="Минимум 8 символа"
              value={password}
              onChange={(event) => {
                setPassword(event.target.value);
                setErrors((current) => ({ ...current, password: '' }));
                setStatusMessage('');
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
            <p className="form-message" role="status">
              {statusMessage}
            </p>
          )}

          <button type="submit" className="auth-submit-button">
            Създай профил
            <span aria-hidden="true">→</span>
          </button>
        </form>

        <p className="auth-switch">
          Вече имаш профил? <Link to="/login">Влез тук</Link>
        </p>
      </div>
    </section>
  );
}

export default RegisterPage;
