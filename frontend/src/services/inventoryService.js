import api from "./api";

export const getInventory = () =>
  api.get("/inventory");

export const getInventoryById = (id) =>
  api.get(`/inventory/${id}`);

export const createInventory = (data) =>
  api.post("/inventory", data);

export const stockIn = (id, data) =>
  api.post(`/inventory/${id}/stock-in`, data);

export const stockOut = (id, data) =>
  api.post(`/inventory/${id}/stock-out`, data);

export const getLowStock = () =>
  api.get("/inventory/low-stock");

export const getTotalValue = () =>
  api.get("/inventory/total-value");

export const getInventoryByWarehouse = (id) =>
  api.get(`/inventory/warehouse/${id}`);

export const getInventoryByProduct = (id) =>
  api.get(`/inventory/product/${id}`);
export const updateReorderLevel = (id, data) =>
  api.patch(`/inventory/${id}/reorder-level`, data);
