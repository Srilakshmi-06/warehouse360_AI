import api from "./api";

export const getMovements = () =>
  api.get("/stock-movements");

export const getMovementsByWarehouse = (id) =>
  api.get(`/stock-movements/warehouse/${id}`);

export const getMovementsByProduct = (id) =>
  api.get(`/stock-movements/product/${id}`);

export const getMovementsByType = (type) =>
  api.get(`/stock-movements/type/${type}`);

export const getMovementsByDate = (startDate, endDate) =>
  api.get("/stock-movements/date-range", {
    params: { startDate, endDate }
  });