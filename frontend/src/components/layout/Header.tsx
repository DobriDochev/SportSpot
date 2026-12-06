import { useState } from 'react';
import { NavLink } from 'react-router';

function Header() {
  const [isMenuOpen, setIsMenuOpen] = useState(false);

  function closeMenu() {
    setIsMenuOpen(false);
  }

  return (
    <header className="site-header">
      <div className="header-container">
        <NavLink to="/" className="brand" onClick={closeMenu}>
          <span className="brand-icon">S</span>
          <span>SportSpot</span>
        </NavLink>

        <button
          type="button"
          className="menu-toggle"
          aria-label={isMenuOpen ? 'Затвори менюто' : 'Отвори менюто'}
          aria-expanded={isMenuOpen}
          aria-controls="primary-navigation"
          onClick={() => setIsMenuOpen((current) => !current)}
        >
          <span aria-hidden="true">{isMenuOpen ? '✕' : '☰'}</span>
        </button>

        <div
          id="primary-navigation"
          className={`header-menu${isMenuOpen ? ' is-open' : ''}`}
        >
          <nav className="main-navigation" aria-label="Основна навигация">
            <NavLink
              to="/"
              end
              className={({ isActive }) => (isActive ? 'active' : undefined)}
              onClick={closeMenu}
            >
              Начало
            </NavLink>

            <NavLink
              to="/facilities"
              className={({ isActive }) => (isActive ? 'active' : undefined)}
              onClick={closeMenu}
            >
              Спортни обекти
            </NavLink>

            <NavLink
              to="/events"
              className={({ isActive }) => (isActive ? 'active' : undefined)}
              onClick={closeMenu}
            >
              Събития
            </NavLink>
          </nav>

          <div className="header-actions">
            <NavLink to="/login" className="login-link" onClick={closeMenu}>
              Вход
            </NavLink>

            <NavLink
              to="/register"
              className="register-link"
              onClick={closeMenu}
            >
              Регистрация
            </NavLink>
          </div>
        </div>
      </div>
    </header>
  );
}

export default Header;
