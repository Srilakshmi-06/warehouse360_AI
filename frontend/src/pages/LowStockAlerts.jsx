import { useState } from "react";
import { Link } from "react-router-dom";
import { Filter, Records, RecordTable } from "../components/Records";
import { matches, secondary, useRecords } from "../components/recordUtils";
import { getLowStock } from "../services/inventoryService";

const columns = [
  ["Product", "productName"], ["SKU", "sku"], ["Warehouse", "warehouseName"],
  ["Available", (row) => <span className="font-semibold text-amber-800">{row.availableQuantity}</span>],
  ["Reorder level", "reorderLevel"], ["Incoming", "incomingQuantity"],
];

export default function LowStockAlerts() {
  const state = useRecords(getLowStock);
  const [rows = []] = state.data;
  const [query, setQuery] = useState("");
  const visibleRows = rows.filter((row) => matches(query, row.productName, row.sku, row.warehouseName));
  return (
    <Records title="Low stock alerts" description="Inventory at or below its available-stock reorder level." state={state}
      action={<Link className={secondary} to="/inventory">Manage inventory</Link>}
      filters={<Filter title="Search product, SKU or warehouse" value={query} onChange={setQuery} />}>
      <RecordTable columns={columns} rows={visibleRows} empty={query ? "No alerts match your search." : "No low stock alerts."} />
    </Records>
  );
}
