import { useState } from "react";
import { Link } from "react-router-dom";
import { useAuth } from "../authContext";
import RecordForm from "../components/RecordForm";
import { Filter, Records, RecordTable } from "../components/Records";
import { matches, money, primary, secondary, useRecords } from "../components/recordUtils";
import { createInventory, getInventory, stockIn, stockOut, updateReorderLevel } from "../services/inventoryService";
import { getProducts } from "../services/productService";
import { getWarehouses } from "../services/warehouseService";

const level = { name: "reorderLevel", title: "Reorder level", numeric: true, min: 0, defaultValue: 10 };
const quantity = { name: "quantity", title: "Quantity", numeric: true, min: 1, max: 2147483647 };
const remarks = { name: "remarks", title: "Remarks", type: "textarea", optional: true, maxLength: 500 };

export default function Inventory() {
  const { isAdmin } = useAuth();
  const state = useRecords(getInventory, getWarehouses, getProducts);
  const [rows = [], warehouses = [], products = []] = state.data;
  const [warehouse, setWarehouse] = useState("");
  const [query, setQuery] = useState("");
  const [editor, setEditor] = useState(null);
  const warehouseOptions = warehouses.map(({ id, name }) => ({ value: id, label: name }));
  const activeWarehouses = warehouses.filter(({ status }) => status === "ACTIVE").map(({ id, name }) => ({ value: id, label: name }));
  const productOptions = products.filter(({ status }) => status === "ACTIVE").map(({ id, name, sku }) => ({ value: id, label: `${name} (${sku})` }));
  const visibleRows = rows.filter((row) => (!warehouse || String(row.warehouseId) === warehouse) && matches(query, row.productName, row.sku));
  const columns = [
    ["Product", "productName"], ["SKU", "sku"], ["Warehouse", "warehouseName"], ["On hand", "quantity"],
    ["Reserved", "reservedQuantity"], ["Available", "availableQuantity"], ["Incoming", "incomingQuantity"],
    ["Reorder level", "reorderLevel"], ["Value", (row) => money(row.inventoryValue)],
  ];
  const forms = {
    create: {
      title: "Add inventory", onSave: createInventory,
      fields: [
        { name: "warehouseId", title: "Warehouse", options: activeWarehouses, numeric: true },
        { name: "productId", title: "Product", options: productOptions, numeric: true },
        { ...quantity, title: "Opening quantity", min: 0, defaultValue: 0 }, level,
      ],
    },
    in: { title: "Stock in", onSave: (data) => stockIn(editor.row.id, data), fields: [quantity, remarks] },
    out: { title: "Stock out", onSave: (data) => stockOut(editor.row.id, data), fields: [{ ...quantity, max: editor?.row?.availableQuantity }, remarks] },
    reorder: { title: "Edit reorder level", onSave: (data) => updateReorderLevel(editor.row.id, data), fields: [level] },
  };
  return (
    <Records title="Inventory" description="Track on-hand, reserved, available and incoming stock by warehouse." state={state}
      action={isAdmin && <button type="button" className={primary} disabled={state.loading || Boolean(state.error) || !activeWarehouses.length || !productOptions.length}
        onClick={() => setEditor({ type: "create" })}>Add inventory</button>}
      filters={<><Filter title="Warehouse" options={warehouseOptions} value={warehouse} onChange={setWarehouse} />
        <Filter title="Search product or SKU" value={query} onChange={setQuery} /></>}>
      {isAdmin && (!activeWarehouses.length || !productOptions.length) && (
        <p className="rounded-lg border border-blue-200 bg-blue-50 p-3 text-sm text-blue-900">
          Add an active <Link className="underline" to="/warehouses">warehouse</Link> and <Link className="underline" to="/products">product</Link> to open an inventory record.
        </p>
      )}
      <RecordTable columns={columns} rows={visibleRows} empty="No inventory records found."
        actions={(row) => <>
          <button type="button" className={secondary} onClick={() => setEditor({ type: "in", row })}>Stock in</button>
          <button type="button" className={secondary} disabled={!row.availableQuantity}
            onClick={() => setEditor({ type: "out", row })}>Stock out</button>
          {isAdmin && <button type="button" className={secondary} onClick={() => setEditor({ type: "reorder", row })}>Reorder level</button>}
        </>} />
      {editor && <RecordForm {...forms[editor.type]} initial={editor.type === "reorder" ? editor.row : undefined} onClose={() => setEditor(null)}
        onSaved={state.refresh} message="Inventory saved.">
        {editor.row && <p className="text-sm text-slate-600">{editor.row.productName} · {editor.row.warehouseName}</p>}
      </RecordForm>}
    </Records>
  );
}
