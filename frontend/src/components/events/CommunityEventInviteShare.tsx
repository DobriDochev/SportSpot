import { useState } from 'react';

import './CommunityEventInviteShare.css';

interface CommunityEventInviteShareProps {
  inviteUrl: string;
}

function CommunityEventInviteShare({
  inviteUrl,
}: CommunityEventInviteShareProps) {
  const [message, setMessage] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);

  async function handleCopy() {
    try {
      await navigator.clipboard.writeText(inviteUrl);

      setCopied(true);
      setMessage('Линкът за покана е копиран успешно.');
    } catch {
      setCopied(false);
      setMessage(
        'Копирането не беше разрешено от браузъра. Можеш да маркираш и копираш линка ръчно.',
      );
    }
  }

  async function handleShare() {
    if (!navigator.share) {
      await handleCopy();
      return;
    }

    try {
      await navigator.share({
        title: 'Покана за спортно събитие в SportSpot',
        text: 'Присъедини се към нашата спортна среща!',
        url: inviteUrl,
      });

      setMessage('Споделянето е завършено.');
    } catch (error) {
      if (error instanceof Error && error.name === 'AbortError') {
        return;
      }

      setMessage(
        'Споделянето не беше успешно. Можеш да копираш линка.',
      );
    }
  }

  return (
    <section className="community-invite-share">
      <div className="community-invite-share-heading">
        <span aria-hidden="true">✉️</span>

        <div>
          <h3>Покани приятели</h3>

          <p>
            Изпрати уникалния линк на хората,
            с които искаш да спортуваш.
          </p>
        </div>
      </div>

      <label htmlFor="community-invite-url">
        Линк за покана
      </label>

      <input
        id="community-invite-url"
        type="text"
        value={inviteUrl}
        readOnly
        onFocus={(event) => event.target.select()}
      />

      <div className="community-invite-share-actions">
        <button
          type="button"
          className="community-invite-copy-button"
          onClick={handleCopy}
        >
          {copied ? 'Копирано ✓' : 'Копирай линка'}
        </button>

        <button
          type="button"
          className="community-invite-share-button"
          onClick={handleShare}
        >
          Сподели
          <span aria-hidden="true">↗</span>
        </button>
      </div>

      {message && (
        <p
          className="community-invite-share-message"
          role="status"
          aria-live="polite"
        >
          {message}
        </p>
      )}
    </section>
  );
}

export default CommunityEventInviteShare;
