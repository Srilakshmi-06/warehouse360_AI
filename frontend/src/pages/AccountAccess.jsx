import { useState } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import { Warehouse } from "lucide-react";
import { useAuth } from "../authContext";
import { apiError, control, primary } from "../components/recordUtils";
import api from "../services/api";

export default function AccountAccess({ signup = false }) {
  const { user, signIn } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);

  if (user) return <Navigate to={location.state?.from || "/"} replace />;

  async function submit(event) {
    event.preventDefault();
    if (saving) return;
    const fields = new FormData(event.currentTarget);
    const email = String(fields.get("email")).trim();
    const password = String(fields.get("password"));
    setError("");
    if (signup && password !== fields.get("confirmPassword")) {
      setError("Passwords must match.");
      return;
    }
    setSaving(true);
    try {
      if (signup) {
        await api.post("/auth/signup", { email, password });
        navigate("/login", { replace: true, state: { registered: true } });
      } else {
        await signIn(email, password);
      }
    } catch (requestError) {
      setError(apiError(requestError));
    } finally {
      setSaving(false);
    }
  }

  return (
    <main className="grid min-h-screen place-items-center p-4">
      <section className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-7 shadow-sm">
        <div className="mb-5 flex items-center gap-3 text-sm font-semibold text-blue-800">
          <Warehouse aria-hidden="true" size={21} /> Warehouse360
        </div>
        <h1 className="text-2xl font-bold">{signup ? "Create staff account" : "Sign in"}</h1>
        {location.state?.registered && <p role="status" className="mt-3 rounded-lg bg-green-50 p-3 text-sm text-green-800">Account created. Sign in to continue.</p>}
        <form onSubmit={submit} className="mt-5 space-y-4">
          <label className="block space-y-1 text-sm font-medium">
            <span>Email</span>
            <input className={control} type="email" name="email" autoComplete="username" required maxLength={254} />
          </label>
          <label className="block space-y-1 text-sm font-medium">
            <span>Password</span>
            <input className={control} type="password" name="password" required
              minLength={signup ? 12 : undefined} maxLength={72} autoComplete={signup ? "new-password" : "current-password"} />
          </label>
          {signup && <label className="block space-y-1 text-sm font-medium">
            <span>Confirm password</span>
            <input className={control} type="password" name="confirmPassword" required minLength={12}
              maxLength={72} autoComplete="new-password" />
          </label>}
          {error && <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-800">{error}</p>}
          <button type="submit" className={primary + " w-full"} disabled={saving}>
            {signup ? "Create account" : "Sign in"}
          </button>
        </form>
        <p className="mt-5 text-sm text-slate-600">
          {signup ? "Already have an account? " : "New warehouse staff? "}
          <Link className="font-medium text-blue-700 underline" to={signup ? "/login" : "/signup"}>
            {signup ? "Sign in" : "Create an account"}
          </Link>
        </p>
      </section>
    </main>
  );
}
