import { lazy, Suspense } from 'react';
import { HelmetProvider } from 'react-helmet-async';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import { ToastProvider } from './components/Toast';
import { ProtectedRoute } from './components/ProtectedRoute';
import { Layout } from './components/Layout';
import { useAuth } from './context/AuthContext';
import { Login } from './pages/Login';
import { Register } from './pages/Register';
import { ForgotPassword } from './pages/ForgotPassword';
import { ResetPassword } from './pages/ResetPassword';
import { Privacy } from './pages/Privacy';
import { Terms } from './pages/Terms';
import { NotFound } from './pages/NotFound';
import { FAQ } from './pages/FAQ';
import { Eligibility } from './pages/Eligibility';
import { VerifyEmail } from './pages/VerifyEmail';
import { ErrorBoundary } from './components/ErrorBoundary';
import { GoldenMotionProvider } from './motion';

const AdminLayout = lazy(() => import('./components/AdminLayout').then(m => ({ default: m.AdminLayout })));
const AdminOverview = lazy(() => import('./pages/admin/AdminOverview').then(m => ({ default: m.AdminOverview })));
const AdminHospitals = lazy(() => import('./pages/admin/AdminHospitals').then(m => ({ default: m.AdminHospitals })));
const AdminHospitalDetail = lazy(() => import('./pages/admin/AdminHospitalDetail').then(m => ({ default: m.AdminHospitalDetail })));
const AdminDonors = lazy(() => import('./pages/admin/AdminDonors').then(m => ({ default: m.AdminDonors })));
const AdminDonorDetail = lazy(() => import('./pages/admin/AdminDonorDetail').then(m => ({ default: m.AdminDonorDetail })));
const AdminRequests = lazy(() => import('./pages/admin/AdminRequests').then(m => ({ default: m.AdminRequests })));
const AdminRequestDetail = lazy(() => import('./pages/admin/AdminRequestDetail').then(m => ({ default: m.AdminRequestDetail })));
const AdminProfile = lazy(() => import('./pages/admin/AdminProfile').then(m => ({ default: m.AdminProfile })));
const AdminAccount = lazy(() => import('./pages/admin/Account').then(m => ({ default: m.AdminAccount })));
const AdminEmail = lazy(() => import('./pages/admin/AdminEmail').then(m => ({ default: m.AdminEmail })));
const AdminCsvImport = lazy(() => import('./pages/admin/AdminCsvImport').then(m => ({ default: m.AdminCsvImport })));
const AdminAudit = lazy(() => import('./pages/admin/Audit').then(m => ({ default: m.AdminAudit })));
const AdminChat = lazy(() => import('./pages/admin/AdminChat').then(m => ({ default: m.AdminChat })));

const DonorDashboard = lazy(() => import('./pages/donor/Dashboard').then(m => ({ default: m.DonorDashboard })));
const DonorProfile = lazy(() => import('./pages/donor/Profile').then(m => ({ default: m.DonorProfile })));
const DonorSettings = lazy(() => import('./pages/donor/Settings').then(m => ({ default: m.DonorSettings })));
const DonorHistory = lazy(() => import('./pages/donor/History').then(m => ({ default: m.DonorHistory })));
const NearbyRequests = lazy(() => import('./pages/donor/NearbyRequests').then(m => ({ default: m.NearbyRequests })));
const MyResponses = lazy(() => import('./pages/donor/MyResponses').then(m => ({ default: m.MyResponses })));

const HospitalDashboard = lazy(() => import('./pages/hospital/Dashboard').then(m => ({ default: m.HospitalDashboard })));
const CreateRequest = lazy(() => import('./pages/hospital/CreateRequest').then(m => ({ default: m.CreateRequest })));
const RequestHistory = lazy(() => import('./pages/hospital/RequestHistory').then(m => ({ default: m.RequestHistory })));
const RequestTracker = lazy(() => import('./pages/hospital/RequestTracker').then(m => ({ default: m.RequestTracker })));
const HospitalSettings = lazy(() => import('./pages/hospital/Settings').then(m => ({ default: m.HospitalSettings })));
const HospitalStaff = lazy(() => import('./pages/hospital/Staff').then(m => ({ default: m.HospitalStaff })));
const HospitalProfile = lazy(() => import('./pages/hospital/Profile').then(m => ({ default: m.HospitalProfile })));

const AdminGuard = ({ children }) => {
  const { user, loading } = useAuth();
  if (loading) return null;
  if (!user || user.role !== 'ADMIN') return <NotFound />;
  return children;
};

const LoadingFallback = () => (
  <div className="min-h-screen flex items-center justify-center bg-midnight">
    <div className="animate-spin w-16 h-16 border-4 border-gold border-t-transparent rounded-full"></div>
  </div>
);

/** Wrap lazy page components in Suspense + per-route ErrorBoundary */
const Page = ({ component: Comp, homeHref }) => (
  <ErrorBoundary homeHref={homeHref}>
    <Suspense fallback={<LoadingFallback />}>
      <Comp />
    </Suspense>
  </ErrorBoundary>
);

function App() {
  return (
    <GoldenMotionProvider>
      <HelmetProvider>
        <BrowserRouter>
        <AuthProvider>
          <ToastProvider>
            <Routes>
              <Route path="/login" element={<Login />} />
              <Route path="/register" element={<Register />} />
              <Route path="/forgot-password" element={<ForgotPassword />} />
              <Route path="/reset-password" element={<ResetPassword />} />
              <Route path="/privacy" element={<Privacy />} />
              <Route path="/terms" element={<Terms />} />
              <Route path="/faq" element={<FAQ />} />
              <Route path="/eligibility" element={<Eligibility />} />
              <Route path="/verify-email" element={<VerifyEmail />} />
            <Route path="/" element={<Navigate to="/login" replace />} />
            
            <Route path="/donor" element={<ProtectedRoute role="DONOR"><Layout /></ProtectedRoute>}>
              <Route index element={<Page component={DonorDashboard} homeHref="/donor" />} />
              <Route path="profile" element={<Page component={DonorProfile} homeHref="/donor" />} />
              <Route path="settings" element={<Page component={DonorSettings} homeHref="/donor" />} />
              <Route path="history" element={<Page component={DonorHistory} homeHref="/donor" />} />
              <Route path="eligibility" element={<Page component={Eligibility} homeHref="/donor" />} />
              <Route path="nearby" element={<Page component={NearbyRequests} homeHref="/donor" />} />
              <Route path="responses" element={<Page component={MyResponses} homeHref="/donor" />} />
            </Route>

            <Route path="/hospital" element={<ProtectedRoute role="REQUESTER"><Layout /></ProtectedRoute>}>
              <Route index element={<Page component={HospitalDashboard} homeHref="/hospital" />} />
              <Route path="create" element={<Page component={CreateRequest} homeHref="/hospital" />} />
              <Route path="history" element={<Page component={RequestHistory} homeHref="/hospital/history" />} />
              <Route path="requests/:id" element={<Page component={RequestTracker} homeHref="/hospital/history" />} />
              <Route path="settings" element={<Page component={HospitalSettings} homeHref="/hospital" />} />
              <Route path="staff" element={<Page component={HospitalStaff} homeHref="/hospital" />} />
              <Route path="profile" element={<Page component={HospitalProfile} homeHref="/hospital" />} />
            </Route>

            <Route path="/admin" element={<AdminGuard><ProtectedRoute role="ADMIN"><Suspense fallback={<LoadingFallback />}><AdminLayout /></Suspense></ProtectedRoute></AdminGuard>}>
              <Route index element={<Page component={AdminOverview} homeHref="/admin" />} />
              <Route path="hospitals" element={<Page component={AdminHospitals} homeHref="/admin" />} />
              <Route path="hospitals/:id" element={<Page component={AdminHospitalDetail} homeHref="/admin/hospitals" />} />
              <Route path="donors" element={<Page component={AdminDonors} homeHref="/admin" />} />
              <Route path="donors/:id" element={<Page component={AdminDonorDetail} homeHref="/admin/donors" />} />
              <Route path="requests" element={<Page component={AdminRequests} homeHref="/admin" />} />
              <Route path="requests/:id" element={<Page component={AdminRequestDetail} homeHref="/admin/requests" />} />
              <Route path="profile" element={<Page component={AdminProfile} homeHref="/admin" />} />
              <Route path="account" element={<Page component={AdminAccount} homeHref="/admin" />} />
              <Route path="email" element={<Page component={AdminEmail} homeHref="/admin" />} />
              <Route path="import" element={<Page component={AdminCsvImport} homeHref="/admin/email" />} />
              <Route path="audit" element={<Page component={AdminAudit} homeHref="/admin" />} />
              <Route path="chat" element={<Page component={AdminChat} homeHref="/admin" />} />
              <Route path="*" element={<NotFound />} />
            </Route>

            <Route path="*" element={<NotFound />} />
          </Routes>
        </ToastProvider>
      </AuthProvider>
    </BrowserRouter>
      </HelmetProvider>
    </GoldenMotionProvider>
  );
}

export default App;
