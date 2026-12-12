import { useEffect, useState } from "react";
import { Link } from "react-router-dom";

import {
  Warehouse,
  Package,
  Boxes,
  TriangleAlert,
  IndianRupee,
  Truck,
  Bot,
  Upload,
  RefreshCw,
  ArrowRight
} from "lucide-react";

import {
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  Legend,
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell
} from "recharts";

import toast from "react-hot-toast";

import StatCard from "../components/StatCard";
import Loader from "../components/Loader";
import { useAuth } from "../authContext";

import { getWarehouses } from "../services/warehouseService";
import { getProducts } from "../services/productService";

import {
  getInventory,
  getLowStock,
  getTotalValue
} from "../services/inventoryService";

import { getMovements } from "../services/movementService";
import { getTransfers } from "../services/transferService";

const transferColors = {
  REQUESTED: "#3b82f6",
  APPROVED: "#8b5cf6",
  DISPATCHED: "#f59e0b",
  RECEIVED: "#10b981",
  REJECTED: "#ef4444",
  CANCELLED: "#94a3b8"
};

const formatCurrency = (value) =>
  new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0
  }).format(value);

export default function Dashboard() {
  const { isAdmin } = useAuth();

  const [warehouses, setWarehouses] = useState([]);
  const [products, setProducts] = useState([]);
  const [inventory, setInventory] = useState([]);
  const [movements, setMovements] = useState([]);
  const [transfers, setTransfers] = useState([]);
  const [lowStock, setLowStock] = useState([]);
  const [totalValue, setTotalValue] = useState(0);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(false);

  const fetchDashboardData = async () => {

    try {
      setLoading(true);
      setError(false);

      const [
        warehouseRes,
        productRes,
        inventoryRes,
        movementRes,
        transferRes,
        lowStockRes,
        valueRes
      ] = await Promise.all([
        getWarehouses(),
        getProducts(),
        getInventory(),
        getMovements(),
        getTransfers(),
        getLowStock(),
        getTotalValue()
      ]);

      setWarehouses(warehouseRes.data);
      setProducts(productRes.data);
      setInventory(inventoryRes.data);
      setMovements(movementRes.data);
      setTransfers(transferRes.data);
      setLowStock(lowStockRes.data);

      setTotalValue(
        valueRes.data.totalInventoryValue || 0
      );

    } catch (err) {

      console.error(err);
      setError(true);

      toast.error("Unable to load dashboard data");

    } finally {

      setLoading(false);
    }
  };

  useEffect(() => {
    fetchDashboardData();
  }, []);

  const totalStock = inventory.reduce(
    (sum, item) => sum + item.quantity,
    0
  );

  const activeTransfers = transfers.filter(
    (transfer) =>
      ["REQUESTED", "APPROVED", "DISPATCHED"]
        .includes(transfer.status)
  ).length;

  const warehouseChartData = warehouses.map(
    (warehouse) => {

      const items = inventory.filter(
        (item) => item.warehouseId === warehouse.id
      );

      return {
        name: warehouse.name,

        stock: items.reduce(
          (sum, item) => sum + item.quantity,
          0
        ),

        available: items.reduce(
          (sum, item) =>
            sum + (item.availableQuantity ?? item.quantity),
          0
        )
      };
    }
  );

  const transferChartData = Object.keys(transferColors)
    .map((status) => ({
      name: status,
      value: transfers.filter(
        (transfer) => transfer.status === status
      ).length
    }))
    .filter((item) => item.value > 0);

  if (loading) {
    return <Loader />;
  }

  if (error) {
    return (
      <div className="bg-white rounded-xl p-10
                      text-center border border-slate-200">

        <TriangleAlert
          className="mx-auto text-red-500 mb-4"
          size={40}
        />

        <h2 className="text-xl font-bold">
          Unable to connect to backend
        </h2>

        <p className="text-slate-500 mt-2 mb-5">
          Check whether Spring Boot is running on port 8082
          and all dashboard APIs are working.
        </p>

        <button
          onClick={fetchDashboardData}
          className="bg-blue-600 text-white px-5 py-2
                     rounded-lg"
        >
          Try Again
        </button>

      </div>
    );
  }

  return (
    <div className="space-y-6">

      {/* Page heading */}

      <div className="flex flex-wrap items-center
                      justify-between gap-4">

        <div>
          <h1 className="text-3xl font-bold text-slate-900">
            Dashboard
          </h1>

          <p className="text-slate-500 mt-1">
            Monitor your warehouse operations in one place.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          {isAdmin && (
            <Link to="/bulk-import"
              className="inline-flex items-center gap-2 rounded-lg border border-slate-200 bg-white px-4 py-2.5 text-sm font-medium text-slate-800 hover:bg-slate-50">
              <Upload size={16} aria-hidden="true" /> Bulk Import
            </Link>
          )}
          <Link
            to="/assistant"
            className="inline-flex items-center gap-2 rounded-lg bg-blue-700 px-4 py-2.5
                       text-sm font-semibold text-white hover:bg-blue-800
                       focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-700"
          >
            <Bot size={18} aria-hidden="true" />
            Ask AI Assistant
          </Link>
          <button
            type="button"
            onClick={fetchDashboardData}
            className="flex items-center gap-2 bg-white
                       border border-slate-200 px-4 py-2.5
                       rounded-lg hover:bg-slate-50 text-sm"
          >
            <RefreshCw size={16} />
            Refresh Data
          </button>
        </div>

      </div>

      {/* Statistics cards */}

      <div className="grid grid-cols-1 sm:grid-cols-2
                      xl:grid-cols-3 gap-5">

        <StatCard
          title="Total Warehouses"
          value={warehouses.length}
          icon={Warehouse}
          color="blue"
          subtitle="Registered warehouse locations"
        />

        <StatCard
          title="Total Products"
          value={products.length}
          icon={Package}
          color="purple"
          subtitle="Products in the catalogue"
        />

        <StatCard
          title="Total Stock Units"
          value={totalStock.toLocaleString("en-IN")}
          icon={Boxes}
          color="green"
          subtitle="Physical stock across warehouses"
        />

        <StatCard
          title="Low Stock Items"
          value={lowStock.length}
          icon={TriangleAlert}
          color="red"
          subtitle="Inventory requiring attention"
        />

        <StatCard
          title="Inventory Value"
          value={formatCurrency(totalValue)}
          icon={IndianRupee}
          color="cyan"
          subtitle="Current value of physical stock"
        />

        <StatCard
          title="Active Transfers"
          value={activeTransfers}
          icon={Truck}
          color="orange"
          subtitle="Pending and in-transit transfers"
        />

      </div>

      {/* Dashboard charts */}

      <div className="grid grid-cols-1 xl:grid-cols-3 gap-5">

        <div className="xl:col-span-2 bg-white p-5
                        rounded-xl border border-slate-200
                        shadow-sm min-w-0">

          <h2 className="text-lg font-semibold">
            Warehouse Stock Overview
          </h2>

          <p className="text-sm text-slate-500 mb-6">
            Physical stock compared with available stock
          </p>

          {warehouseChartData.length === 0 ? (
            <p className="text-center text-slate-400 py-20">
              No warehouse data available
            </p>
          ) : (
            <ResponsiveContainer width="100%" height={300}>
              <BarChart data={warehouseChartData}>

                <CartesianGrid
                  strokeDasharray="3 3"
                  vertical={false}
                  stroke="#e2e8f0"
                />

                <XAxis
                  dataKey="name"
                  tick={{ fontSize: 11 }}
                />

                <YAxis allowDecimals={false} />

                <Tooltip />

                <Legend />

                <Bar
                  dataKey="stock"
                  name="Physical Stock"
                  fill="#2563eb"
                  radius={[5, 5, 0, 0]}
                />

                <Bar
                  dataKey="available"
                  name="Available Stock"
                  fill="#93c5fd"
                  radius={[5, 5, 0, 0]}
                />

              </BarChart>
            </ResponsiveContainer>
          )}

        </div>

        {/* Transfer status chart */}

        <div className="bg-white p-5 rounded-xl
                        border border-slate-200 shadow-sm
                        min-w-0">

          <h2 className="text-lg font-semibold">
            Transfer Status
          </h2>

          <p className="text-sm text-slate-500">
            Distribution of stock transfers
          </p>

          {transferChartData.length === 0 ? (

            <div className="h-64 flex flex-col
                            items-center justify-center
                            text-slate-400">

              <Truck size={40} />

              <p className="mt-3 text-sm">
                No transfers yet
              </p>

            </div>

          ) : (

            <ResponsiveContainer width="100%" height={300}>

              <PieChart>

                <Pie
                  data={transferChartData}
                  dataKey="value"
                  nameKey="name"
                  innerRadius={55}
                  outerRadius={85}
                  paddingAngle={4}
                >
                  {transferChartData.map((entry) => (
                    <Cell
                      key={entry.name}
                      fill={transferColors[entry.name]}
                    />
                  ))}
                </Pie>

                <Tooltip />

                <Legend
                  wrapperStyle={{ fontSize: 11 }}
                />

              </PieChart>

            </ResponsiveContainer>

          )}

        </div>

      </div>

      {/* Recent stock movements */}

      <div className="bg-white rounded-xl border
                      border-slate-200 shadow-sm">

        <div className="p-5 flex flex-wrap items-center
                        justify-between gap-3">

          <div>
            <h2 className="text-lg font-semibold">
              Recent Stock Movements
            </h2>

            <p className="text-sm text-slate-500">
              Latest inventory transactions
            </p>
          </div>

          <Link
            to="/stock-movements"
            className="flex items-center gap-2 text-blue-600
                       text-sm font-medium hover:underline"
          >
            View All
            <ArrowRight size={16} />
          </Link>

        </div>

        <div className="overflow-x-auto">

          <table className="w-full text-sm text-left">

            <thead className="bg-slate-50 text-slate-500">

              <tr>
                <th className="px-5 py-4">Product</th>
                <th className="px-5 py-4">Warehouse</th>
                <th className="px-5 py-4">Movement</th>
                <th className="px-5 py-4">Quantity</th>
                <th className="px-5 py-4">Balance</th>
                <th className="px-5 py-4">Date</th>
              </tr>

            </thead>

            <tbody>

              {movements.length === 0 ? (

                <tr>
                  <td
                    colSpan={6}
                    className="text-center py-10 text-slate-400"
                  >
                    No stock movements recorded
                  </td>
                </tr>

              ) : (

                movements.slice(0, 5).map((movement) => {

                  const outgoing = [
                    "STOCK_OUT",
                    "TRANSFER_OUT"
                  ].includes(movement.movementType);

                  return (

                    <tr
                      key={movement.id}
                      className="border-t border-slate-100
                                 hover:bg-slate-50"
                    >

                      <td className="px-5 py-4">

                        <p className="font-medium">
                          {movement.productName}
                        </p>

                        <p className="text-xs text-slate-400">
                          {movement.sku}
                        </p>

                      </td>

                      <td className="px-5 py-4">
                        {movement.warehouseName}
                      </td>

                      <td className="px-5 py-4">

                        <span className={`px-2.5 py-1
                          rounded-full text-xs font-medium
                          whitespace-nowrap
                          ${outgoing
                            ? "bg-red-100 text-red-700"
                            : "bg-green-100 text-green-700"
                          }`}
                        >
                          {movement.movementType.replaceAll("_", " ")}
                        </span>

                      </td>

                      <td className={`px-5 py-4 font-semibold
                        ${outgoing
                          ? "text-red-600"
                          : "text-green-600"
                        }`}
                      >
                        {outgoing ? "-" : "+"}
                        {movement.quantity}
                      </td>

                      <td className="px-5 py-4">
                        {movement.currentQuantity}
                      </td>

                      <td className="px-5 py-4
                                     whitespace-nowrap
                                     text-slate-500">

                        {new Date(
                          movement.movementDate
                        ).toLocaleDateString("en-IN")}

                      </td>

                    </tr>
                  );
                })
              )}

            </tbody>

          </table>

        </div>

      </div>

      {/* Low stock preview */}

      <div className="bg-white rounded-xl border
                      border-slate-200 shadow-sm p-5">

        <div className="flex items-center justify-between
                        flex-wrap gap-3 mb-5">

          <div className="flex items-center gap-3">

            <div className="p-3 bg-orange-100
                            text-orange-600 rounded-lg">
              <TriangleAlert size={22} />
            </div>

            <div>
              <h2 className="font-semibold text-lg">
                Low Stock Alerts
              </h2>

              <p className="text-sm text-slate-500">
                Products requiring replenishment
              </p>
            </div>

          </div>

          <Link
            to="/low-stock"
            className="text-blue-600 text-sm font-medium"
          >
            View All Alerts
          </Link>

        </div>

        {lowStock.length === 0 ? (

          <p className="text-green-600 text-sm py-4">
            All inventory items have sufficient available stock.
          </p>

        ) : (

          <div className="space-y-3">

            {lowStock.slice(0, 4).map((item) => (

              <div
                key={item.id}
                className="flex items-center justify-between
                           flex-wrap gap-3 border
                           border-orange-100 bg-orange-50
                           rounded-lg p-4"
              >

                <div>
                  <p className="font-semibold text-slate-800">
                    {item.productName}
                  </p>

                  <p className="text-xs text-slate-500">
                    {item.warehouseName}
                  </p>
                </div>

                <div className="text-right">

                  <p className="font-bold text-orange-700">
                    {item.availableQuantity ?? item.quantity} units
                  </p>

                  <p className="text-xs text-slate-500">
                    Reorder level: {item.reorderLevel}
                  </p>

                </div>

              </div>

            ))}

          </div>

        )}

      </div>

    </div>
  );
}
