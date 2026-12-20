
import type { ReactNode } from 'react';
import './App.css';

import { BrowserRouter, Navigate, Route, Routes } from 'react-router';

import MainLayout from './components/layout/MainLayout';
import HomePage from './pages/HomePage';
import FacilitiesPage from './pages/FacilitiesPage';
import SearchPage from './pages/SearchPage';
import EventsPage from './pages/EventsPage';
import LoginPage from './pages/LoginPage';
import RegisterPage from './pages/RegisterPage';
import OwnerDashboardPage from './pages/OwnerDashboardPage';
import AdminDashboardPage from './pages/AdminDashboardPage';
import ComplaintPage from './pages/ComplaintPage';
import InvitePage from './pages/InvitePage';
import NotFoundPage from './pages/NotFoundPage';

import { AuthProvider } from './services/AuthProvider';
import { useAuth } from './services/useAuth';
import type { UserRole } from './types/auth';

interface RequireRoleProps {
  requiredRole: UserRole;
  children: ReactNode;
}

function RequireRole({ requiredRole, children }: RequireRoleProps) {
  const { account, isAuthenticated } = useAuth();

  if (!isAuthenticated || !account) {
    return <Navigate to="/login" replace />;
  }

  if (account.role !== requiredRole) {
    return <Navigate to="/" replace />;
  }

  return <>{children}</>;
}

function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route element={<MainLayout />}>
            <Route index element={<HomePage />} />
            <Route path="facilities" element={<FacilitiesPage />} />
            <Route path="search" element={<SearchPage />} />
            <Route path="events" element={<EventsPage />} />
            <Route path="login" element={<LoginPage />} />
            <Route path="register" element={<RegisterPage />} />

            <Route
              path="complaints"
              element={
                <RequireRole requiredRole="PLAYER">
                  <ComplaintPage />
                </RequireRole>
              }
            />

            <Route
              path="owner"
              element={
                <RequireRole requiredRole="OWNER">
                  <OwnerDashboardPage />
                </RequireRole>
              }
            />

            <Route
              path="admin"
              element={
                <RequireRole requiredRole="ADMIN">
                  <AdminDashboardPage />
                </RequireRole>
              }
            />

            <Route path="invite/:token" element={<InvitePage />} />
            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
