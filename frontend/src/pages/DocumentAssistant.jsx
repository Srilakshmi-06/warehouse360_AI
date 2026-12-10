import { useState } from "react";
import api from "../services/api";
import { apiError, control, primary } from "../components/recordUtils";

export default function DocumentAssistant() {
  const [question, setQuestion] = useState("");
  const [result, setResult] = useState(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function ask(event) {
    event.preventDefault();
    if (busy || !question.trim()) return;
    setBusy(true);
    setResult(null);
    setError("");
    try {
      const { data } = await api.post("/assistant/ask", { question: question.trim() });
      setResult(data);
    } catch (requestError) {
      setError(apiError(requestError));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="mx-auto max-w-3xl space-y-5">
      <header>
        <h1 className="text-2xl font-bold tracking-tight">Document assistant</h1>
        <p className="mt-1 text-sm text-slate-600">Ask a question about warehouse manuals and procedures.</p>
      </header>
      <form onSubmit={ask} className="space-y-3 rounded-xl border border-slate-200 bg-white p-5">
        <label className="block space-y-1 text-sm font-medium">
          <span>Your question</span>
          <textarea value={question} onChange={(event) => setQuestion(event.target.value)}
            required maxLength={600} rows={3} className={control}
            placeholder="What should I check before dispatching a transfer?" />
        </label>
        <button type="submit" disabled={busy || !question.trim()} className={primary}>
          {busy ? "Searching documents…" : "Ask"}
        </button>
      </form>
      {error && <p role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">{error}</p>}
      {result && (
        <article aria-live="polite" className="space-y-3 rounded-xl border border-slate-200 bg-white p-5">
          <h2 className="font-semibold">Answer</h2>
          <p className="whitespace-pre-wrap text-sm text-slate-700">{result.answer}</p>
          {result.sources.length > 0 && (
            <div>
              <h3 className="text-sm font-semibold">Sources</h3>
              <ul className="mt-1 list-disc space-y-1 pl-5 text-sm text-slate-600">
                {result.sources.map(({ document, page }) => (
                  <li key={JSON.stringify([document, page])}>{document}, page {page}</li>
                ))}
              </ul>
            </div>
          )}
        </article>
      )}
    </section>
  );
}
