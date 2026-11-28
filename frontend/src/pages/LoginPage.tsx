import { Link } from 'react-router';

function LoginPage() {
  return (
    <section className="placeholder-page auth-page">
      <span className="eyebrow">РАДВАМЕ СЕ ДА ТЕ ВИДИМ ОТНОВО</span>
      <h1>Вход в SportSpot</h1>
      <p>
        Влез в профила си, за да управляваш своите спортни активности.
      </p>

      <div className="placeholder-panel auth-panel">
        <span className="placeholder-icon">👋</span>
        <h2>Входът предстои</h2>
        <p>
          Формата за вход и удостоверяването на потребителите ще бъдат
          реализирани в следващ етап от разработката.
        </p>
        <Link to="/register" className="text-link">
          Все още нямаш профил? Регистрирай се
        </Link>
      </div>
    </section>
  );
}

export default LoginPage;
