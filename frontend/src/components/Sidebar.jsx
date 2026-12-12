import { NavLink } from "react-router-dom";
import { useAuth } from "../authContext";
import {
  LayoutDashboard,
  Warehouse,
  Package,
  Boxes,
  ArrowLeftRight,
  ClipboardList,
  BellRing,
  BookOpen,
  X
} from "lucide-react";

const menuItems = [
  { name: "Dashboard", path: "/", icon: LayoutDashboard },
  { name: "Warehouses", path: "/warehouses", icon: Warehouse },
  { name: "Products", path: "/products", icon: Package },
  { name: "Inventory", path: "/inventory", icon: Boxes },
  { name: "Stock Movements", path: "/stock-movements", icon: ClipboardList },
  { name: "Stock Transfers", path: "/stock-transfers", icon: ArrowLeftRight },
  { name: "Low Stock Alerts", path: "/low-stock", icon: BellRing },
  { name: "AI Warehouse Assistant", path: "/assistant", icon: BookOpen }
];

export default function Sidebar({ isOpen, onClose }) {
  const { user, isAdmin } = useAuth();
  return (
    <aside
      className={`fixed top-0 left-0 h-screen w-64 bg-slate-900
      text-white flex flex-col z-50 transition-transform
      duration-300 lg:translate-x-0
      ${isOpen ? "translate-x-0" : "-translate-x-full"}`}
    >
      <div className="p-6 border-b border-slate-700">
        <div className="flex items-center gap-3">
          <div className="bg-blue-600 p-3 rounded-xl">
            <Warehouse size={24} />
          </div>

          <div>
            <h1 className="text-xl font-bold">Warehouse360</h1>
            <p className="text-xs text-slate-400">
              Inventory Management
            </p>
          </div>

          <button
            onClick={onClose}
            className="lg:hidden"
            aria-label="Close sidebar"
          >
            <X size={20} />
          </button>
        </div>
      </div>

      <div className="px-5 pt-6 pb-3 text-xs
                      font-semibold text-slate-500 tracking-wider">
        WORKSPACE
      </div>

      <nav className="flex-1 px-3 space-y-2 overflow-y-auto">
        {menuItems.map(({ name, path, icon: Icon }) => (
          <NavLink
            key={path}
            to={path}
            end={path === "/"}
            onClick={onClose}
            className={({ isActive }) =>
              `flex items-center gap-3 px-4 py-3 rounded-lg
               text-sm font-medium transition-colors
               ${
                 isActive
                   ? "bg-blue-600 text-white"
                   : "text-slate-300 hover:bg-slate-800"
               }`
            }
          >
            <Icon size={20} />
            {name}
          </NavLink>
        ))}
      </nav>

      <div className="p-5 border-t border-slate-700">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded-full bg-blue-600
                          flex items-center justify-center font-bold">
            {user.email[0].toUpperCase()}
          </div>

          <div className="min-w-0">
            <p className="text-sm font-semibold">{isAdmin ? "Administrator" : "Warehouse staff"}</p>
            <p className="text-xs text-slate-400">
              <span className="block truncate" title={user.email}>{user.email}</span>
            </p>
          </div>
        </div>
      </div>
    </aside>
  );
}
