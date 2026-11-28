import { useParams } from 'react-router';

function InvitePage() {
  const { token } = useParams<{ token: string }>();

  return (
    <section className="placeholder-page">
      <span className="eyebrow">СПОРТЪТ Е ПО-ЗАБАВЕН ЗАЕДНО</span>
      <h1>Покана за спортно събитие</h1>
      <p>
        Получил си покана да се присъединиш към спортна активност в SportSpot.
      </p>

      <div className="placeholder-panel">
        <span className="placeholder-icon">✉️</span>
        <h2>Поканата предстои</h2>
        <p>
          Страницата за преглед и приемане на покани ще бъде реализирана
          в следващ етап от проекта.
        </p>
        <p className="invite-token">
          Код на поканата: {token ?? 'не е зададен'}
        </p>
      </div>
    </section>
  );
}

export default InvitePage;
