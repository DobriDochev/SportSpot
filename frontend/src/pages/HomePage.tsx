import { Link } from 'react-router';

function HomePage() {
  return (
    <div className="home-page">
      <section className="hero-section">
        <div className="hero-content">
          <span className="eyebrow">ТВОЯТ СПОРТ. ТВОЕТО МЯСТО.</span>

          <h1>
            Намери мястото
            <br />
            за следващата си
            <br />
            <span>голяма игра.</span>
          </h1>

          <p>
            Открий спортни обекти, планирай следващата си игра
            и се свържи с хора, които споделят страстта ти към спорта.
          </p>

          <Link to="/facilities" className="primary-button">
            Разгледай спортните обекти
            <span aria-hidden="true">→</span>
          </Link>
        </div>

        <div className="hero-decoration" aria-hidden="true">
          <div className="hero-circle hero-circle-large" />
          <div className="hero-circle hero-circle-small" />
          <span className="hero-sport-icon">⚽</span>
          <span className="hero-label">PLAY MORE.</span>
        </div>
      </section>

      <section className="features-section">
        <div className="section-heading">
          <span className="eyebrow">SPORTSPOT ВЪЗМОЖНОСТИ</span>
          <h2>Всичко за твоята следваща игра</h2>
          <p>
            Необходимите инструменти за по-лесно организиране на спортните ти активности.
          </p>
        </div>

        <div className="feature-grid">
          <article className="feature-card">
            <span className="feature-icon">📍</span>
            <h3>Спортни обекти</h3>
            <p>
              Откривай спортни терени и места за активност на едно място.
            </p>
          </article>

          <article className="feature-card">
            <span className="feature-icon">🌤️</span>
            <h3>Прогноза за времето</h3>
            <p>
              Съобразявай спортните си планове с метеорологичните условия.
            </p>
          </article>

          <article className="feature-card">
            <span className="feature-icon">📅</span>
            <h3>Резервации и събития</h3>
            <p>
              Организирай игри и следи предстоящите спортни събития.
            </p>
          </article>
        </div>
      </section>
    </div>
  );
}

export default HomePage;
