import { lazy, Suspense } from "react";
import { BrowserRouter, Link, Navigate, Route, Routes, useLocation } from "react-router-dom";
import { Toaster } from "react-hot-toast";
import MainLayout from "./layouts/MainLayout";
import AuthProvider from "./components/AuthProvider";
import DocumentAssistant from "./pages/DocumentAssistant";
import AccountAccess from "./pages/AccountAccess";
import { useAuth } from "./authContext";
import Loader from "./components/Loader";
import Warehouses from "./pages/Warehouses";
import Products from "./pages/Products";
import Inventory from "./pages/Inventory";
import StockMovements from "./pages/StockMovements";
import StockTransfers from "./pages/StockTransfers";
import LowStockAlerts from "./pages/LowStockAlerts";
import BulkImport from "./pages/BulkImport";

const Dashboard = lazy(() => import("./pages/Dashboard"));

function PrivateLayout() {
  const { user } = useAuth();
  const location = useLocation();
  return user ? <MainLayout /> : (
    <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
  );
}

function NotFound() {
  return <section className="space-y-3 rounded-xl bg-white p-8">
    <h1 className="text-2xl font-bold">Page not found</h1>
    <Link to="/" className="text-blue-700 underline">Back to dashboard</Link>
  </section>;
}

function AdminBulkImport() {
  const { isAdmin } = useAuth();
  return isAdmin ? <BulkImport /> : <Navigate to="/" replace />;
}

export default function App() {
  return (
    <BrowserRouter>
      <Toaster position="top-right" />
      <AuthProvider>
      <Routes>
        <Route path="/login" element={<AccountAccess key="login" />} />
        <Route path="/signup" element={<AccountAccess key="signup" signup />} />
        <Route element={<PrivateLayout />}>
          <Route index element={<Suspense fallback={<Loader />}><Dashboard /></Suspense>} />
          <Route path="/warehouses" element={<Warehouses />} />
          <Route path="/products" element={<Products />} />
          <Route path="/inventory" element={<Inventory />} />
          <Route path="/stock-movements" element={<StockMovements />} />
          <Route path="/stock-transfers" element={<StockTransfers />} />
          <Route path="/low-stock" element={<LowStockAlerts />} />
          <Route path="/assistant" element={<DocumentAssistant />} />
          <Route path="/bulk-import" element={<AdminBulkImport />} />
          <Route path="*" element={<NotFound />} />
        </Route>
      </Routes>
      </AuthProvider>
    </BrowserRouter>
  );
}
