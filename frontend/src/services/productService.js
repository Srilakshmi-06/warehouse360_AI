import api from "./api";

export const getProducts = () =>
  api.get("/products");

export const getProductById = (id) =>
  api.get(`/products/${id}`);

export const createProduct = (data) =>
  api.post("/products", data);

export const updateProduct = (id, data) =>
  api.put(`/products/${id}`, data);

export const deleteProduct = (id) =>
  api.delete(`/products/${id}`);

export const searchProducts = (name) =>
  api.get("/products/search", {
    params: { name }
  });

export const getProductsByCategory = (category) =>
  api.get(`/products/category/${category}`);