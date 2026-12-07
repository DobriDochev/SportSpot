import './App.css';

import { BrowserRouter, Route, Routes } from 'react-router';

import MainLayout from './components/layout/MainLayout';
import HomePage from './pages/HomePage';
import FacilitiesPage from './pages/FacilitiesPage';
import SearchPage from './pages/SearchPage';
import EventsPage from './pages/EventsPage';
import LoginPage from './pages/LoginPage';
import RegisterPage from './pages/RegisterPage';
import OwnerDashboardPage from './pages/OwnerDashboardPage';
import AdminDashboardPage from './pages/AdminDashboardPage';
import InvitePage from './pages/InvitePage';
import NotFoundPage from './pages/NotFoundPage';

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<MainLayout />}>
          <Route index element={<HomePage />} />
          <Route path="facilities" element={<FacilitiesPage />} />
          <Route path="search" element={<SearchPage />} />
          <Route path="events" element={<EventsPage />} />
          <Route path="login" element={<LoginPage />} />
          <Route path="register" element={<RegisterPage />} />
          <Route path="owner" element={<OwnerDashboardPage />} />
          <Route path="admin" element={<AdminDashboardPage />} />
          <Route path="invite/:token" element={<InvitePage />} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}

export default App;
