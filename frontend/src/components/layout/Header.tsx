import { NavLink } from 'react-router';

function Header() {
  return (
    <header className="site-header">
      <div className="header-container">
        <NavLink to="/" className="brand">
          <span className="brand-icon">S</span>
          <span>SportSpot</span>
        </NavLink>

        <nav className="main-navigation" aria-label="Основна навигация">
          <NavLink to="/" end>
            Начало
          </NavLink>

          <NavLink to="/facilities">
            Спортни обекти
          </NavLink>

          <NavLink to="/events">
            Събития
          </NavLink>
        </nav>

        <div className="header-actions">
          <NavLink to="/login" className="login-link">
            Вход
          </NavLink>

          <NavLink to="/register" className="register-link">
            Регистрация
          </NavLink>
        </div>
      </div>
    </header>
  );
}

export default Header;
