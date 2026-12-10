import api from "./api";

export const getTransfers = () =>
  api.get("/transfers");

export const getTransferById = (id) =>
  api.get(`/transfers/${id}`);

export const createTransfer = (data) =>
  api.post("/transfers", data);

export const approveTransfer = (id, data) =>
  api.put(`/transfers/${id}/approve`, data);

export const rejectTransfer = (id, data) =>
  api.put(`/transfers/${id}/reject`, data);

export const dispatchTransfer = (id, data) =>
  api.put(`/transfers/${id}/dispatch`, data);

export const receiveTransfer = (id, data) =>
  api.put(`/transfers/${id}/receive`, data);

export const cancelTransfer = (id, data) =>
  api.put(`/transfers/${id}/cancel`, data);

export const getTransfersByStatus = (status) =>
  api.get(`/transfers/status/${status}`);