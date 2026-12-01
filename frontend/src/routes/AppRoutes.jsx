import { Navigate, Route, Routes, useParams } from 'react-router-dom';
import AppLayout from '../layouts/AppLayout';
import ProfileLayout from '../layouts/ProfileLayout';
import AuthScreen from '../pages/AuthScreen';
import ForgotPasswordPage from '../pages/ForgotPasswordPage';
import AdminUsersPage from '../pages/admin/AdminUsersPage';
import AdminAuditLogsPage from '../pages/admin/AdminAuditLogsPage';
import AdminStoresPage from '../pages/admin/AdminStoresPage';
import AdminCatalogPage from '../pages/admin/AdminCatalogPage';
import AdminDashboardPage from '../pages/admin/AdminDashboardPage';
import AdminOrdersPage from '../pages/admin/AdminOrdersPage';
import AdminRefundsPage from '../pages/admin/AdminRefundsPage';
import AdminPayoutsPage from '../pages/admin/AdminPayoutsPage';
import AdminFinancePage from '../pages/admin/AdminFinancePage';
import PaymentReconciliationPage from '../pages/admin/PaymentReconciliationPage';
import ProfilePage from '../pages/ProfilePage';
import AddressPage from '../pages/AddressPage';
import MyStorePage from '../pages/MyStorePage';
import PasswordPage from '../pages/PasswordPage';
import CustomerLanding from '../pages/customer/CustomerLanding';
import StoresPage, { StoreDetailPage } from '../pages/customer/StoresPage';
import BatchCatalogPage, { BatchDetailPage } from '../pages/customer/BatchCatalogPage';
import { CustomerCartPage, CheckoutInfoPage, CheckoutPaymentPage, CustomerPaymentPage, CustomerPaymentCompletePage, PaymentResultPage, CustomerOrdersPage, CustomerOrderDetailPage } from '../pages/customer/CustomerOrderFlow';
import StoreRegistrationPage from '../pages/store/StoreRegistrationPage';
import StoreProfilePage from '../pages/store/StoreProfilePage';
import StoreStaffPage from '../pages/store/StoreStaffPage';
import OwnerReviewsPage from '../pages/store/OwnerReviewsPage';
import StoreCatalogPage from '../pages/store/StoreCatalogPage';
import CatalogCategoriesPage from '../pages/store/CatalogCategoriesPage';
import StoreOrdersPage, { StoreOrderDetailPage } from '../pages/store/StoreOrdersPage';
import StorePickupPage from '../pages/store/StorePickupPage';
import StoreRevenuePage from '../pages/store/StoreRevenuePage';
import { AnonymousRoute, PasswordChangeRoute, ProtectedRoute, RoleRoute } from './RouteGuards';
import { STORE_ROLES } from './paths';

function OldCustomerOrderRedirect() {
  const { orderId } = useParams();
  return <Navigate to={`/me/orders/${orderId}`} replace />;
}

function OldBatchRedirect() {
  const { batchId } = useParams();
  return <Navigate to={`/batches/${batchId}`} replace />;
}

export default function AppRoutes() {
  return <Routes>
    <Route path="/customer" element={<Navigate to="/" replace />} />
    <Route element={<AppLayout />}>
      <Route path="/" element={<CustomerLanding />} />
      <Route path="/stores" element={<StoresPage />} />
      <Route path="/stores/:id" element={<StoreDetailPage />} />
      <Route path="/batches" element={<BatchCatalogPage />} />
      <Route path="/batches/:batchId" element={<BatchDetailPage />} />
      <Route path="/payment/result" element={<PaymentResultPage />} />
    </Route>
    <Route element={<AnonymousRoute />}>
      <Route path="/login" element={<AuthScreen mode="login" />} />
      <Route path="/admin/login" element={<AuthScreen mode="login" portal="admin" />} />
      <Route path="/store/login" element={<AuthScreen mode="login" portal="store" />} />
      <Route path="/register" element={<AuthScreen mode="register" />} />
      <Route path="/forgot-password" element={<ForgotPasswordPage />} />
    </Route>
    <Route element={<PasswordChangeRoute />}>
      <Route path="/change-password" element={<AuthScreen mode="change-password" />} />
    </Route>
    <Route element={<ProtectedRoute />}>
      <Route element={<AppLayout />}>
        <Route element={<ProfileLayout />}>
          <Route path="/me" element={<ProfilePage />} />
          <Route path="/me/password" element={<PasswordPage />} />
          <Route element={<RoleRoute roles={['CUSTOMER']} />}>
            <Route path="/me/address" element={<AddressPage />} />
            <Route path="/me/orders" element={<CustomerOrdersPage />} />
            <Route path="/me/orders/:orderId" element={<CustomerOrderDetailPage />} />
          </Route>
          <Route element={<RoleRoute roles={['CUSTOMER', 'STORE_OWNER']} />}>
            <Route path="/me/store" element={<MyStorePage />} />
          </Route>
        </Route>
        <Route element={<RoleRoute roles={['CUSTOMER']} />}>
          <Route path="/customer/batches" element={<Navigate to="/batches" replace />} />
          <Route path="/store/register" element={<StoreRegistrationPage />} />
          <Route path="/customer/batches/:batchId" element={<OldBatchRedirect />} />
          <Route path="/customer/cart" element={<CustomerCartPage />} />
          <Route path="/customer/checkout" element={<CheckoutInfoPage />} />
          <Route path="/customer/checkout/payment" element={<CheckoutPaymentPage />} />
          <Route path="/customer/payment/:orderId" element={<CustomerPaymentPage />} />
          <Route path="/customer/payment/:orderId/complete" element={<CustomerPaymentCompletePage />} />
          <Route path="/customer/orders" element={<Navigate to="/me/orders" replace />} />
          <Route path="/customer/orders/:orderId" element={<OldCustomerOrderRedirect />} />
        </Route>
        <Route element={<RoleRoute roles={STORE_ROLES} />}>
          <Route path="/store/orders" element={<StoreOrdersPage />} />
          <Route path="/store/orders/:orderId" element={<StoreOrderDetailPage />} />
          <Route path="/store/pickup" element={<StorePickupPage />} />
          <Route path="/store/batches" element={<StoreCatalogPage />} />
          <Route path="/store/categories" element={<CatalogCategoriesPage />} />
        </Route>
        <Route element={<RoleRoute roles={['STORE_OWNER']} />}>
          <Route path="/store/profile" element={<StoreProfilePage />} />
          <Route path="/store/staff" element={<StoreStaffPage />} />
          <Route path="/store/revenue" element={<StoreRevenuePage />} />
          <Route path="/store/reviews" element={<OwnerReviewsPage />} />
        </Route>
        <Route element={<RoleRoute roles={['ADMIN']} />}>
          <Route path="/admin/dashboard" element={<AdminDashboardPage />} />
          <Route path="/admin/users" element={<AdminUsersPage />} />
          <Route path="/admin/orders" element={<AdminOrdersPage />} />
          <Route path="/admin/refunds" element={<AdminRefundsPage />} />
          <Route path="/admin/payouts" element={<AdminPayoutsPage />} />
          <Route path="/admin/finance" element={<AdminFinancePage />} />
          <Route path="/admin/payment-reconciliation" element={<PaymentReconciliationPage />} />
          <Route path="/admin/audit" element={<AdminAuditLogsPage />} />
          <Route path="/admin/stores" element={<AdminStoresPage />} />
          <Route path="/admin/categories" element={<AdminCatalogPage />} />
        </Route>
      </Route>
    </Route>
    <Route path="*" element={<Navigate to="/" replace />} />
  </Routes>;
}
