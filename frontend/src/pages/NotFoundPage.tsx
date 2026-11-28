import { Link } from 'react-router';

function NotFoundPage() {
  return (
    <section className="placeholder-page not-found-page">
      <span className="eyebrow">ГРЕШКА 404</span>
      <h1>Страницата не е намерена</h1>
      <p>
        Изглежда, че страницата, която търсиш, не съществува
        или адресът е въведен неправилно.
      </p>

      <Link to="/" className="primary-button">
        Обратно към началото
        <span aria-hidden="true">→</span>
      </Link>
    </section>
  );
}

export default NotFoundPage;
