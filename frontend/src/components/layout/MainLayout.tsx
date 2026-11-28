import { Outlet } from 'react-router';
import Header from './Header';

function MainLayout() {
  return (
    <div className="app-container">
      <Header />

      <main className="main-content">
        <Outlet />
      </main>

      <footer className="site-footer">
        <p>© {new Date().getFullYear()} SportSpot. Всички права запазени.</p>
      </footer>
    </div>
  );
}

export default MainLayout;
