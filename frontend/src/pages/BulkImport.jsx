import { useEffect, useRef, useState } from "react";
import { Download, Upload } from "lucide-react";
import { useSearchParams } from "react-router-dom";
import api from "../services/api";
import { apiError, control, primary, secondary } from "../components/recordUtils";

const endpoint = "/bulk-import";
const kinds = {
  WAREHOUSES: ["Warehouses", "Adds new warehouse codes. Existing codes are skipped."],
  PRODUCTS: ["Products", "Adds new product SKUs. Existing SKUs are skipped."],
  INVENTORY: ["New inventory", "Uses warehouse codes and SKUs already in Warehouse360. Blank opening quantity means zero and blank reorder level means 10."],
  ADJUSTMENTS: ["Stock adjustments", "Adjusts existing inventory using signed quantities. Combine changes for each warehouse and SKU into one row."],
};
const pageSize = 25;

async function downloadCsv(path, filename) {
  const { data } = await api.get(path, { responseType: "blob" });
  const url = URL.createObjectURL(data);
  const link = document.createElement("a");
  link.href = url;
  link.download = filename;
  link.click();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function ImportTable({ title, columns, rows }) {
  const [page, setPage] = useState(0);
  const pages = Math.max(1, Math.ceil(rows.length / pageSize));
  const current = Math.min(page, pages - 1);
  return (
    <section className="space-y-3 rounded-xl border border-slate-200 bg-white p-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="font-semibold text-slate-900">{title}</h2>
        {pages > 1 && <div className="flex items-center gap-2 text-xs">
          <button type="button" className={secondary} disabled={current === 0} onClick={() => setPage(current - 1)}>Previous</button>
          <span>{current + 1} of {pages}</span>
          <button type="button" className={secondary} disabled={current >= pages - 1} onClick={() => setPage(current + 1)}>Next</button>
        </div>}
      </div>
      <div className="overflow-x-auto">
        <table className="w-full border-collapse text-left text-sm">
          <thead className="bg-slate-100">
            <tr>{columns.map(([key, label]) => <th scope="col" className="whitespace-nowrap px-3 py-2" key={key}>{label}</th>)}</tr>
          </thead>
          <tbody>
            {rows.slice(current * pageSize, (current + 1) * pageSize).map((row, index) => (
              <tr className="border-b border-slate-100" key={current * pageSize + index}>
                {columns.map(([key]) => <td className="break-words px-3 py-2 text-slate-700" key={key}>{row[key]}</td>)}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}

export default function BulkImport() {
  const [params, setParams] = useSearchParams();
  const id = params.get("import");
  const [kind, setKind] = useState("WAREHOUSES");
  const [file, setFile] = useState(null);
  const [job, setJob] = useState(null);
  const [busy, setBusy] = useState("");
  const [error, setError] = useState("");
  const input = useRef(null);
  const request = useRef(null);
  const active = job?.id === id ? job : null;
  const selectedKind = active?.kind ?? kind;

  useEffect(() => {
    if (!id || active) return;
    const load = new AbortController();
    api.get(`${endpoint}/${id}`, { signal: load.signal })
      .then(({ data }) => setJob(data))
      .catch((failure) => {
        if (!load.signal.aborted) setError(apiError(failure));
      });
    return () => load.abort();
  }, [id, active]);

  useEffect(() => () => request.current?.abort(), []);

  async function run(label, action) {
    if (request.current) return;
    const running = new AbortController();
    request.current = running;
    setBusy(label);
    setError("");
    try {
      await action(running.signal);
    } catch (failure) {
      if (!running.signal.aborted) setError(apiError(failure));
    } finally {
      request.current = null;
      if (!running.signal.aborted) setBusy("");
    }
  }

  function selectKind(value) {
    setKind(value);
    setJob(null);
    setFile(null);
    setError("");
    if (input.current) input.current.value = "";
    setParams({});
  }

  function validate(event) {
    event.preventDefault();
    if (!file) return;
    run("Validating CSV…", async (signal) => {
      const form = new FormData();
      form.append("file", file);
      const { data } = await api.post(`${endpoint}/preview/${selectedKind}`, form, { signal });
      setJob(data);
      setParams({ import: data.id });
      setFile(null);
      if (input.current) input.current.value = "";
    });
  }

  function apply() {
    run("Applying import…", async (signal) => {
      let current = active;
      if (current.state === "VALIDATED") {
        const { data } = await api.post(`${endpoint}/${current.id}/confirm`, null, { signal });
        current = data;
        setJob(data);
      }
      while (current.state === "RUNNING" && !signal.aborted) {
        const { data } = await api.post(`${endpoint}/${current.id}/advance`, { processed: current.processed }, { signal });
        current = data;
        setJob(data);
      }
    });
  }

  return (
    <section className="mx-auto max-w-6xl space-y-5">
      <header>
        <h1 className="text-3xl font-bold text-slate-900">Bulk Import</h1>
        <p className="mt-1 text-slate-600">Import warehouses and products first, then add or adjust inventory.</p>
      </header>

      <form onSubmit={validate} className="space-y-4 rounded-xl border border-slate-200 bg-white p-5">
        <label className="block max-w-sm text-sm font-medium">
          Import type
          <select className={control} value={selectedKind} disabled={Boolean(busy)} onChange={(event) => selectKind(event.target.value)}>
            {Object.entries(kinds).map(([value, [name]]) => <option key={value} value={value}>{name}</option>)}
          </select>
        </label>
        <p className="text-sm text-slate-600">{kinds[selectedKind][1]}</p>
        <button type="button" className={secondary} disabled={Boolean(busy)} onClick={() => run("Downloading template…",
          () => downloadCsv(`${endpoint}/templates/${selectedKind}`, `warehouse360-${selectedKind.toLowerCase()}-template.csv`))}>
          <Download className="mr-2 inline" size={16} /> Download CSV template
        </button>
        <label className="block max-w-md text-sm font-medium">
          UTF-8 CSV file
          <input ref={input} type="file" accept=".csv,text/csv" className={control} disabled={Boolean(busy)}
            onChange={(event) => setFile(event.target.files[0] ?? null)} />
        </label>
        <p className="text-xs text-slate-600">Up to 1 MB and 2,000 data rows. Replace the sample rows before uploading.</p>
        <button type="submit" className={primary} disabled={!file || Boolean(busy)}>
          <Upload className="mr-2 inline" size={16} /> Validate CSV
        </button>
      </form>

      {busy && <p role="status" className="text-sm text-slate-700">{busy}</p>}
      {error && <p role="alert" className="rounded-xl border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>}
      {active && (
        <>
          <section className="space-y-4 rounded-xl border border-slate-200 bg-white p-5" aria-label="Import summary">
            <h2 className="font-semibold text-slate-900">{active.state === "COMPLETE" ? "Import complete" : "Import preview"}</h2>
            <dl className="flex flex-wrap gap-3">
              {[
                ["CSV rows", active.totalRows],
                [active.kind === "ADJUSTMENTS" ? "Ready adjustments" : "New records", active.ready],
                ["Duplicates", active.duplicates],
                ["Invalid rows", active.invalidRows],
                ["Applied", active.applied],
                ["Skipped during import", active.skipped],
                ["Failed during import", active.failed],
              ].map(([label, count]) => <div key={label} className="rounded-lg bg-slate-100 px-3 py-2">
                <dt className="text-xs text-slate-600">{label}</dt><dd className="text-lg font-semibold">{count}</dd>
              </div>)}
            </dl>
            {active.state !== "VALIDATED" && active.ready > 0 &&
              <label className="block text-sm">
                Processed {active.processed} of {active.ready} ready rows
                <progress className="mt-1 block h-3 w-full accent-blue-700" value={active.processed} max={active.ready} />
              </label>}
            {active.state === "VALIDATED" && active.invalidRows > 0 &&
              <p className="text-sm text-slate-600">Download the errors, correct the CSV, and validate it again.</p>}
            <div className="flex flex-wrap gap-2">
              {active.state === "VALIDATED" && <button type="button" className={primary} disabled={Boolean(busy) || active.invalidRows > 0 || active.ready === 0}
                onClick={apply}>Confirm import</button>}
              {active.state === "RUNNING" && <button type="button" className={primary} disabled={Boolean(busy)} onClick={apply}>Resume import</button>}
              {active.errors.length > 0 && <button type="button" className={secondary} disabled={Boolean(busy)}
                onClick={() => run("Downloading errors…", () => downloadCsv(`${endpoint}/${active.id}/errors.csv`, "warehouse360-import-errors.csv"))}>
                Download error CSV
              </button>}
            </div>
          </section>
          {active.errors.length > 0 && <ImportTable key={`${active.id}-errors`} title="Errors and skipped rows"
            columns={[["row", "CSV row"], ["column", "Column"], ["reason", "Reason"]]} rows={active.errors} />}
          <ImportTable key={active.id} title="Validated rows" columns={[["row", "CSV row"], ["reference", "Reference"],
            ["status", "Status"], ["details", "Details"]]} rows={active.rows} />
        </>
      )}
    </section>
  );
}
