import { Link } from 'react-router';

function RegisterPage() {
  return (
    <section className="placeholder-page auth-page">
      <span className="eyebrow">СТАНИ ЧАСТ ОТ ОБЩНОСТТА</span>
      <h1>Създай профил</h1>
      <p>
        Присъедини се към SportSpot и открий нови възможности за спорт.
      </p>

      <div className="placeholder-panel auth-panel">
        <span className="placeholder-icon">🚀</span>
        <h2>Регистрацията предстои</h2>
        <p>
          Формата за създаване на профил и избор на потребителска роля
          ще бъдат реализирани в следващ етап от проекта.
        </p>
        <Link to="/login" className="text-link">
          Вече имаш профил? Влез тук
        </Link>
      </div>
    </section>
  );
}

export default RegisterPage;
