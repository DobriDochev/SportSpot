import { useState } from 'react';
import { NavLink, useNavigate } from 'react-router';
import { useAuth } from '../../services/useAuth';

function Header() {
  const [isMenuOpen, setIsMenuOpen] = useState(false);

  const { account, isAuthenticated, logout } = useAuth();
  const navigate = useNavigate();

  function closeMenu() {
    setIsMenuOpen(false);
  }

  function handleLogout() {
    logout();
    closeMenu();
    navigate('/');
  }

  const dashboardPath =
    account?.role === 'OWNER'
      ? '/owner'
      : account?.role === 'ADMIN'
        ? '/admin'
        : null;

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
              to="/search"
              className={({ isActive }) => (isActive ? 'active' : undefined)}
              onClick={closeMenu}
            >
              Търсене
            </NavLink>

            <NavLink
              to="/events"
              className={({ isActive }) => (isActive ? 'active' : undefined)}
              onClick={closeMenu}
            >
              Събития
            </NavLink>

            {account?.role === 'PLAYER' && (
              <NavLink
                to="/complaints"
                className={({ isActive }) => (isActive ? 'active' : undefined)}
                onClick={closeMenu}
              >
                Подай сигнал
              </NavLink>
            )}
          </nav>

          <div className="header-actions">
            {isAuthenticated && account ? (
              <>
                <span className="user-greeting">
                  Здравей, {account.displayName}
                </span>

                {dashboardPath && (
                  <NavLink
                    to={dashboardPath}
                    className="login-link"
                    onClick={closeMenu}
                  >
                    {account.role === 'OWNER'
                      ? 'Панел за собственици'
                      : 'Администрация'}
                  </NavLink>
                )}

                <button
                  type="button"
                  className="logout-button"
                  onClick={handleLogout}
                >
                  Изход
                </button>
              </>
            ) : (
              <>
                <NavLink
                  to="/login"
                  className="login-link"
                  onClick={closeMenu}
                >
                  Вход
                </NavLink>

                <NavLink
                  to="/register"
                  className="register-link"
                  onClick={closeMenu}
                >
                  Регистрация
                </NavLink>
              </>
            )}
          </div>
        </div>
      </div>
    </header>
  );
}

export default Header;