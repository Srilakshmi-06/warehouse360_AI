import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { Filter, Records, RecordTable, Status } from "../components/Records";
import { choices, dateTime, matches, useRecords } from "../components/recordUtils";
import { getMovements } from "../services/movementService";

const types = choices(["INITIAL_STOCK", "STOCK_IN", "STOCK_OUT", "TRANSFER_IN", "TRANSFER_OUT"]);
const columns = [
  ["Date", (row) => dateTime(row.movementDate)], ["Product", "productName"], ["SKU", "sku"], ["Warehouse", "warehouseName"],
  ["Type", (row) => <Status value={row.movementType} />], ["Units", "quantity"], ["Before", "previousQuantity"],
  ["After", "currentQuantity"], ["Remarks", "remarks"],
];

export default function StockMovements() {
  const state = useRecords(getMovements);
  const [params] = useSearchParams();
  const movementId = params.get("movement");
  const [rows = []] = state.data;
  const [query, setQuery] = useState("");
  const [type, setType] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const invalidRange = from && to && from > to;
  const visibleRows = rows.filter((row) => {
    const day = row.movementDate.slice(0, 10);
    return (!movementId || String(row.id) === movementId) &&
      (!type || row.movementType === type) && (!from || day >= from) && (!to || day <= to) &&
      matches(query, row.productName, row.sku, row.warehouseName);
  });
  return (
    <Records title="Stock movements" description="Review stock adjustments and the inventory audit trail." state={state}
      filters={<>
        {movementId && <Link className="text-sm text-blue-700 underline" to="/stock-movements">Show all movements</Link>}
        <Filter title="Search product, SKU or warehouse" value={query} onChange={setQuery} />
        <Filter title="Movement type" options={types} value={type} onChange={setType} />
        <Filter title="From date" type="date" value={from} onChange={setFrom} />
        <Filter title="To date" type="date" value={to} onChange={setTo} />
      </>}>
      {invalidRange ? <p role="alert" className="text-sm text-red-800">The end date must be on or after the start date.</p> :
        <RecordTable columns={columns} rows={visibleRows} empty="No matching stock movements." />}
    </Records>
  );
}
