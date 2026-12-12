import { Bell, Menu, CalendarDays } from "lucide-react";
import { useLocation, Link } from "react-router-dom";
import toast from "react-hot-toast";
import { useAuth } from "../authContext";
import { apiError, secondary } from "./recordUtils";

const pageNames = {
  "/": "Dashboard",
  "/warehouses": "Warehouses",
  "/products": "Products",
  "/inventory": "Inventory",
  "/stock-movements": "Stock Movements",
  "/stock-transfers": "Stock Transfers",
  "/low-stock": "Low Stock Alerts",
  "/assistant": "AI Warehouse Assistant",
  "/bulk-import": "Bulk Import"
};

export default function Navbar({ onMenuClick }) {
  const location = useLocation();
  const { signOut } = useAuth();

  const today = new Date().toLocaleDateString("en-IN", {
    day: "numeric",
    month: "short",
    year: "numeric"
  });

  return (
    <header className="sticky top-0 z-30 h-16 bg-white
                       border-b border-slate-200 px-4 md:px-6
                       flex items-center justify-between">

      <div className="flex items-center gap-4">

        <button
          onClick={onMenuClick}
          className="lg:hidden text-slate-600"
          aria-label="Open menu"
        >
          <Menu size={24} />
        </button>

        <div className="flex items-center gap-2 text-sm">
          <span className="hidden sm:inline text-slate-400">
            Workspace /
          </span>

          <span className="font-semibold text-slate-700">
            {pageNames[location.pathname] || "Warehouse360"}
          </span>
        </div>
      </div>

      <div className="flex items-center gap-5">

        <div className="hidden md:flex items-center gap-2
                        text-sm text-slate-500">
          <CalendarDays size={17} />
          {today}
        </div>

        <Link
          to="/low-stock"
          className="p-2 rounded-lg hover:bg-slate-100"
          aria-label="View low stock alerts"
        >
          <Bell size={21} className="text-slate-600" />
        </Link>

        <button type="button" className={secondary}
          onClick={() => signOut().catch((error) => toast.error(apiError(error)))}>
          Sign out
        </button>
      </div>
    </header>
  );
}
