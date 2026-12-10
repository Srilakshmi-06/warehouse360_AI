import { useCallback, useEffect, useState } from "react";

export const control = "w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus-visible:outline-2 focus-visible:outline-blue-600";
export const primary = "rounded-lg bg-blue-700 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-800 disabled:opacity-50";
export const secondary = "rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-medium hover:bg-slate-100 disabled:opacity-50";

export const label = (value) => value?.replaceAll("_", " ").toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase());
export const money = (value) => new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" }).format(value);
export const dateTime = (value) => value ? new Date(value).toLocaleString() : "—";
export const choices = (values) => values.map((value) => ({ value, label: label(value) }));
export const matches = (query, ...values) => values.some((value) => String(value ?? "").toLowerCase().includes(query.trim().toLowerCase()));

export function apiError(error) {
  const data = error.response?.data;
  if (data?.message) return data.message;
  if (!error.response || error.response.status >= 500) return "Could not reach the API. Check that the backend is running.";
  if (data && typeof data === "object" && !data.error) return Object.values(data).join(" ");
  return data?.error || "The request could not be completed.";
}

export function useRecords(first, second, third) {
  const [state, setState] = useState({ data: [], loading: true, error: "" });
  const load = useCallback(async () => {
    try {
      const requests = [first, second, third].filter(Boolean);
      const responses = await Promise.all(requests.map((request) => request()));
      setState({ data: responses.map(({ data }) => data), loading: false, error: "" });
    } catch (error) {
      setState((current) => ({ ...current, loading: false, error: apiError(error) }));
    }
  }, [first, second, third]);

  useEffect(() => { void load(); }, [load]);
  function refresh() {
    setState((current) => ({ ...current, loading: true, error: "" }));
    return load();
  }

  return { ...state, refresh };
}

