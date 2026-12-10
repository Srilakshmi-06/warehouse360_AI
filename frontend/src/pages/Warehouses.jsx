import CatalogPage from "../components/CatalogPage";
import { Status } from "../components/Records";
import { choices } from "../components/recordUtils";
import { createWarehouse, deleteWarehouse, getWarehouses, updateWarehouse } from "../services/warehouseService";

const statuses = choices(["ACTIVE", "INACTIVE", "MAINTENANCE"]);
const fields = [
  { name: "warehouseCode", title: "Warehouse code" },
  { name: "name", title: "Warehouse name" },
  { name: "location", title: "Location" },
  { name: "address", title: "Address", optional: true },
  { name: "capacity", title: "Capacity (units)", numeric: true, min: 1 },
  { name: "contactNumber", title: "Contact number (10 digits)", type: "tel", pattern: "[0-9]{10}", optional: true },
  { name: "status", title: "Status", options: statuses, defaultValue: "ACTIVE" },
];
const columns = [
  ["Code", "warehouseCode"], ["Warehouse", "name"], ["Location", "location"], ["Address", "address"],
  ["Capacity", "capacity"], ["Contact", "contactNumber"], ["Status", (row) => <Status value={row.status} />],
];

export default function Warehouses() {
  return <CatalogPage title="Warehouses" itemName="warehouse" description="Manage warehouse locations and storage capacity."
    fields={fields} columns={columns} searchFields={["warehouseCode", "name", "location"]}
    filters={[{ name: "status", title: "Status", options: statuses }]}
    list={getWarehouses} create={createWarehouse} update={updateWarehouse} remove={deleteWarehouse} />;
}
