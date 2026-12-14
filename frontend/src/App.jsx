import { BrowserRouter, Link, Navigate, Route, Routes } from 'react-router-dom';
import ProtectedRoute from './components/ProtectedRoute.jsx';
import Shell from './components/Shell.jsx';
import AdminDashboardPage from './pages/AdminDashboardPage.jsx';
import CartPage from './pages/CartPage.jsx';
import CheckoutPage from './pages/CheckoutPage.jsx';
import CatalogPage from './pages/CatalogPage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import NotificationsPage from './pages/NotificationsPage';
import OrdersPage from './pages/OrdersPage.jsx';
import ProductPage from './pages/ProductPage.jsx';
import RecoveryPage from './pages/RecoveryPage.jsx';
import SettingsPage from './pages/SettingsPage.jsx';
import RegisterPage from './pages/RegisterPage.jsx';
import SellerDashboardPage from './pages/SellerDashboardPage.jsx';

function AppRoutes() {
  return (
    <Shell>
      <Routes>
        <Route path="/" element={<CatalogPage />} />
        <Route path="/products/:id" element={<ProductPage />} />
        {['/forgot-password','/reset-password','/verify'].map(path => <Route key={path} path={path} element={<RecoveryPage key={path}/>}/>)}
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/cart" element={<ProtectedRoute role="CUSTOMER"><CartPage /></ProtectedRoute>} />
        <Route path="/checkout" element={<ProtectedRoute role="CUSTOMER"><CheckoutPage /></ProtectedRoute>} />
        <Route path="/orders" element={<ProtectedRoute><OrdersPage /></ProtectedRoute>} />
        <Route path="/notifications" element={<ProtectedRoute><NotificationsPage /></ProtectedRoute>} />
        <Route path="/settings" element={<ProtectedRoute><SettingsPage /></ProtectedRoute>} />
        <Route path="/profile" element={<Navigate to="/settings" replace />} />
        <Route path="/seller" element={<ProtectedRoute role="SELLER"><SellerDashboardPage /></ProtectedRoute>} />
        <Route path="/admin" element={<ProtectedRoute role="ADMIN"><AdminDashboardPage /></ProtectedRoute>} />
        <Route path="*" element={<section className="container page-wrap"><div className="empty-state"><h3>That page isn't here</h3><p>Go back to the <Link to="/">collection</Link>.</p></div></section>} />
      </Routes>
    </Shell>
  );
}

export default function App() {
  return <BrowserRouter><AppRoutes /></BrowserRouter>;
}
