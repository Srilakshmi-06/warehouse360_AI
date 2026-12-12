import { useState } from "react";
import { Outlet, useLocation } from "react-router-dom";
import Sidebar from "../components/Sidebar";
import Navbar from "../components/Navbar";

export default function MainLayout() {

  const [sidebarOpen, setSidebarOpen] = useState(false);
  const isAssistant = useLocation().pathname === "/assistant";

  return (
    <div className="min-h-screen bg-slate-100">

      {sidebarOpen && (
        <div
          className="fixed inset-0 bg-black/40 z-40 lg:hidden"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      <Sidebar
        isOpen={sidebarOpen}
        onClose={() => setSidebarOpen(false)}
      />

      <div className="lg:ml-64 min-h-screen">

        <Navbar
          onMenuClick={() => setSidebarOpen(true)}
        />

        <main className={isAssistant ? "h-[calc(100dvh-4rem)]" : "p-4 md:p-6"}>
          <Outlet />
        </main>

        <footer hidden={isAssistant} className="text-center py-5 text-xs text-slate-400">
          © {new Date().getFullYear()} Warehouse360.
          Multi-Warehouse Management System.
        </footer>

      </div>
    </div>
  );
}
