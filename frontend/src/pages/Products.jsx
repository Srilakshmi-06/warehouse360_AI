import CatalogPage from "../components/CatalogPage";
import { Status } from "../components/Records";
import { choices, label, money } from "../components/recordUtils";
import { createProduct, deleteProduct, getProducts, updateProduct } from "../services/productService";

const categories = choices(["ELECTRONICS", "FURNITURE", "CLOTHING", "FOOD", "STATIONERY", "MEDICAL", "AUTOMOTIVE", "HARDWARE", "OTHER"]);
const statuses = choices(["ACTIVE", "INACTIVE", "DISCONTINUED"]);
const fields = [
  { name: "sku", title: "SKU" },
  { name: "name", title: "Product name" },
  { name: "description", title: "Description", type: "textarea", optional: true, maxLength: 1000 },
  { name: "category", title: "Category", options: categories },
  { name: "unitPrice", title: "Unit price (INR)", numeric: true, min: 0, step: "0.01", max: "9999999999.99" },
  { name: "unitOfMeasure", title: "Unit of measure" },
  { name: "status", title: "Status", options: statuses, defaultValue: "ACTIVE" },
];
const columns = [
  ["SKU", "sku"], ["Product", "name"], ["Description", "description"], ["Category", (row) => label(row.category)],
  ["Unit", "unitOfMeasure"], ["Unit price", (row) => money(row.unitPrice)], ["Status", (row) => <Status value={row.status} />],
];

export default function Products() {
  return <CatalogPage title="Products" itemName="product" description="Manage SKUs, categories and prices."
    fields={fields} columns={columns} searchFields={["sku", "name"]}
    filters={[{ name: "category", title: "Category", options: categories }, { name: "status", title: "Status", options: statuses }]}
    list={getProducts} create={createProduct} update={updateProduct} remove={deleteProduct} />;
}
