import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { useAuth } from "../authContext";
import RecordForm from "../components/RecordForm";
import { Filter, Records, RecordTable, Status } from "../components/Records";
import { choices, dateTime, matches, primary, secondary, useRecords } from "../components/recordUtils";
import { approveTransfer, cancelTransfer, createTransfer, dispatchTransfer, getTransfers, receiveTransfer, rejectTransfer } from "../services/transferService";
import { getProducts } from "../services/productService";
import { getWarehouses } from "../services/warehouseService";

const transitions = {
  REQUESTED: [["Approve", approveTransfer, true], ["Reject", rejectTransfer, true], ["Cancel transfer", cancelTransfer, true]],
  APPROVED: [["Dispatch", dispatchTransfer], ["Cancel transfer", cancelTransfer, true]],
  DISPATCHED: [["Receive", receiveTransfer]],
};
const statuses = choices(["REQUESTED", "APPROVED", "REJECTED", "DISPATCHED", "RECEIVED", "CANCELLED"]);
const columns = [
  ["Transfer", (row) => <span className="block w-44 break-all font-mono text-xs">{row.transferCode}</span>],
  ["Requested", (row) => dateTime(row.requestedAt)], ["Source", "sourceWarehouseName"],
  ["Destination", "destinationWarehouseName"], ["Product", "productName"], ["Units", "quantity"],
  ["Status", (row) => <Status value={row.status} />], ["Reason", "reason"], ["Latest remarks", "remarks"],
];

export default function StockTransfers() {
  const { isAdmin } = useAuth();
  const [params] = useSearchParams();
  const transferCode = params.get("transfer");
  const state = useRecords(getTransfers, getWarehouses, getProducts);
  const [rows = [], warehouses = [], products = []] = state.data;
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState("");
  const [creating, setCreating] = useState(false);
  const [action, setAction] = useState(null);
  const warehouseOptions = warehouses.filter((row) => row.status === "ACTIVE").map(({ id, name }) => ({ value: id, label: name }));
  const productOptions = products.filter((row) => row.status === "ACTIVE").map(({ id, name, sku }) => ({ value: id, label: `${name} (${sku})` }));
  const fields = [
    { name: "sourceWarehouseId", title: "Source warehouse", options: warehouseOptions, numeric: true },
    { name: "destinationWarehouseId", title: "Destination warehouse", options: warehouseOptions, numeric: true },
    { name: "productId", title: "Product", options: productOptions, numeric: true },
    { name: "quantity", title: "Quantity", numeric: true, min: 1, max: 2147483647 },
    { name: "reason", title: "Transfer reason", type: "textarea", maxLength: 500 },
  ];
  const canRequest = warehouseOptions.length >= 2 && productOptions.length > 0;
  const visibleRows = rows.filter((row) => (!transferCode || row.transferCode === transferCode) &&
    (!status || row.status === status) &&
    matches(query, row.transferCode, row.productName, row.sku, row.sourceWarehouseName, row.destinationWarehouseName));
  return (
    <Records title="Stock transfers" description="Request, approve, dispatch and receive inter-warehouse stock." state={state}
      action={<button type="button" className={primary} disabled={!canRequest || state.loading || Boolean(state.error)} onClick={() => setCreating(true)}>Request transfer</button>}
      filters={<><Filter title="Search transfers" value={query} onChange={setQuery} />
        {transferCode && <Link className="text-sm text-blue-700 underline" to="/stock-transfers">Show all transfers</Link>}
        <Filter title="Status" options={statuses} value={status} onChange={setStatus} /></>}>
      {!canRequest && <p className="rounded-lg border border-blue-200 bg-blue-50 p-3 text-sm text-blue-900">A transfer request requires two active warehouses and an active product.</p>}
      <RecordTable columns={columns} rows={visibleRows} empty="No matching transfers."
        actions={(row) => transitions[row.status]?.filter(([, , adminOnly]) => isAdmin || !adminOnly).map(([title, save]) => (
          <button type="button" className={secondary} key={title} onClick={() => setAction({ title, save, row })}>{title}</button>
        ))} />
      {creating && <RecordForm title="Request transfer" fields={fields} onSave={createTransfer} onClose={() => setCreating(false)}
        onSaved={state.refresh} message="Transfer requested." submitLabel="Request transfer" />}
      {action && <RecordForm title={action.title} fields={[{ name: "remarks", title: "Remarks", type: "textarea", optional: true, maxLength: 500 }]}
        onSave={(data) => action.save(action.row.id, data)} onClose={() => setAction(null)} onSaved={state.refresh}
        message="Transfer updated." submitLabel={action.title}>
        <p className="text-sm text-slate-600">{action.row.quantity} units of {action.row.productName} · {action.row.sourceWarehouseName} → {action.row.destinationWarehouseName}</p>
      </RecordForm>}
    </Records>
  );
}
