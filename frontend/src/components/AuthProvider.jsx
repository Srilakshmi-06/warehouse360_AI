import { useCallback, useEffect, useState } from "react";
import api from "../services/api";
import { AuthContext } from "../authContext";
import Loader from "./Loader";
import { apiError, secondary } from "./recordUtils";

export default function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const load = useCallback(async () => {
    try {
      const { data } = await api.get("/auth/me");
      setUser(data);
      setError("");
    } catch (requestError) {
      if (requestError.response?.status !== 401) setError(apiError(requestError));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
    const expire = () => setUser(null);
    window.addEventListener("warehouse-session-expired", expire);
    return () => window.removeEventListener("warehouse-session-expired", expire);
  }, [load]);

  async function signIn(email, password) {
    await api.post("/auth/login", new URLSearchParams({ email, password }));
    const { data } = await api.get("/auth/me");
    setUser(data);
  }

  async function signOut() {
    await api.post("/auth/logout");
    setUser(null);
  }

  if (loading) return <Loader />;
  if (error) return (
    <div role="alert" className="mx-auto my-12 max-w-md space-y-3 rounded-xl border border-slate-200 bg-white p-6">
      <p>{error}</p>
      <button type="button" className={secondary} onClick={load}>Retry</button>
    </div>
  );

  return <AuthContext.Provider value={{ user, isAdmin: user?.role === "ADMIN", signIn, signOut }}>
    {children}
  </AuthContext.Provider>;
}
