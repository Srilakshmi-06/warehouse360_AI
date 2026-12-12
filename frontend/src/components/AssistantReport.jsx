import { useRef, useState } from "react";
import { Link } from "react-router-dom";
import { Bar, BarChart, CartesianGrid, Legend, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import api from "../services/api";
import { apiError, secondary } from "./recordUtils";

const colors = ["#2563eb", "#0f766e", "#c2410c"];

function download(blob, filename) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = filename;
  link.click();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

async function savePng(container, report) {
  const source = Array.from(container?.querySelectorAll("svg.recharts-surface") ?? [])
    .find((svg) => svg.getBoundingClientRect().height > 100);
  if (!source) throw new Error("The chart is not ready.");
  const { width, height } = source.getBoundingClientRect();
  const svg = source.cloneNode(true);
  svg.setAttribute("xmlns", "http://www.w3.org/2000/svg");
  svg.setAttribute("width", String(width));
  svg.setAttribute("height", String(height));
  const sourceUrl = URL.createObjectURL(new Blob([new XMLSerializer().serializeToString(svg)], { type: "image/svg+xml;charset=utf-8" }));
  try {
    const image = new Image();
    image.src = sourceUrl;
    await image.decode();
    const canvas = document.createElement("canvas");
    canvas.width = Math.ceil(width * 2);
    canvas.height = Math.ceil((height + 76) * 2);
    const context = canvas.getContext("2d");
    context.scale(2, 2);
    context.fillStyle = "#fff";
    context.fillRect(0, 0, width, height + 76);
    context.fillStyle = "#0f172a";
    context.font = "bold 15px sans-serif";
    context.fillText(report.title, 12, 22, width - 24);
    context.font = "12px sans-serif";
    context.fillText(`${report.chart.unit} · ${new Date(report.capturedAt).toLocaleString()}`, 12, 41, width - 24);
    context.drawImage(image, 0, 49);
    report.chart.series.forEach((column, index) => {
      const x = 12 + index * (width - 24) / report.chart.series.length;
      context.fillStyle = colors[index % colors.length];
      context.fillRect(x, height + 60, 10, 10);
      context.fillStyle = "#0f172a";
      context.fillText(report.columns[column], x + 15, height + 69, (width - 24) / report.chart.series.length - 18);
    });
    const png = await new Promise((resolve) => canvas.toBlob(resolve, "image/png"));
    if (!png) throw new Error("The chart image could not be generated.");
    download(png, `warehouse-report-${report.id}.png`);
  } finally {
    URL.revokeObjectURL(sourceUrl);
  }
}

function ReportChart({ report }) {
  const chart = report.chart;
  const series = chart.series;
  const data = report.chartRows.map((row) => Object.fromEntries([
    ["label", row[chart.labelColumn]],
    ...series.map((column) => [`column${column}`, row[column]]),
  ]));
  const LineOrBar = chart.type === "line" ? LineChart : BarChart;
  const Series = chart.type === "line" ? Line : Bar;
  return (
    <ResponsiveContainer width="100%" height={290}>
      <LineOrBar data={data} accessibilityLayer margin={{ top: 10, right: 12, left: 10, bottom: 8 }}>
        <CartesianGrid stroke="#e2e8f0" vertical={false} />
        <XAxis dataKey="label" tick={{ fontSize: 10 }} minTickGap={20} />
        <YAxis unit={chart.unit === "INR" ? " INR" : ""} tick={{ fontSize: 10 }} width={65} />
        <Tooltip />
        <Legend />
        {series.map((column, index) => (
          <Series key={column} dataKey={`column${column}`} name={report.columns[column]}
            fill={colors[index % colors.length]} stroke={colors[index % colors.length]}
            isAnimationActive={false} {...(Series === Line ? { dot: false, strokeWidth: 2 } : {})} />
        ))}
      </LineOrBar>
    </ResponsiveContainer>
  );
}

export default function AssistantReport({ report, chatId, messageId, onSaved, disabled }) {
  const chartContainer = useRef(null);
  const [error, setError] = useState("");
  const [working, setWorking] = useState(false);
  const path = `/assistant/conversations/${chatId}/messages/${messageId}/reports/${report.id}`;
  const chartVisible = report.chart && report.chartRows.length > 0;

  async function act(work) {
    setError("");
    setWorking(true);
    try {
      await work();
    } catch (failure) {
      setError(apiError(failure));
    } finally {
      setWorking(false);
    }
  }

  return (
    <section className="space-y-3 rounded-xl border border-slate-200 bg-white p-3 sm:p-4" aria-label={report.title}>
      <header>
        <h4 className="font-semibold text-slate-900">{report.title}</h4>
        <p className="mt-1 text-xs text-slate-600">{report.filters}</p>
        <p className="text-xs text-slate-600">Data captured {new Date(report.capturedAt).toLocaleString()}</p>
      </header>
      {Object.keys(report.totals ?? {}).length > 0 && <dl className="flex flex-wrap gap-2">
        {Object.entries(report.totals).map(([label, value]) => <div key={label} className="rounded-md bg-slate-100 px-2 py-1 text-xs">
          <dt className="text-slate-600">{label}</dt>
          <dd className="font-semibold tabular-nums text-slate-900">{value.toLocaleString()}</dd>
        </div>)}
      </dl>}
      {chartVisible && (
        <div ref={chartContainer} className="w-full min-w-0" aria-label={`${report.chart.type} chart in ${report.chart.unit}`}>
          <ReportChart report={report} />
          {report.rowCount > report.chartRows.length && <p className="text-xs text-slate-600">Chart shows the first {report.chartRows.length} rows.</p>}
        </div>
      )}
      {report.rows.length ? (
        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-left text-xs">
            <caption className="sr-only">Report table preview</caption>
            <thead className="bg-slate-100 text-slate-800">
              <tr>{report.columns.map((column) => <th key={column} scope="col" className="whitespace-nowrap px-2 py-2">{column}</th>)}</tr>
            </thead>
            <tbody>
              {report.rows.map((row, index) => (
                <tr key={index} className="border-b border-slate-100">
                  {row.map((value, column) => (
                    <td key={column} className="px-2 py-2 text-slate-700">
                      {report.columns[column] === "Movement ID"
                        ? <Link className="text-blue-700 underline" to={`/stock-movements?movement=${value}`}>{value}</Link>
                        : report.columns[column] === "Transfer code"
                        ? <Link className="text-blue-700 underline" to={`/stock-transfers?transfer=${encodeURIComponent(value)}`}>{value}</Link>
                        : value ?? "—"}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : <p className="text-sm text-slate-600">No records match these filters.</p>}
      <p className="text-xs text-slate-600">Showing {report.rows.length} of {report.rowCount} rows. {report.note}</p>
      <div className="flex flex-wrap gap-2">
        <button type="button" className={secondary} disabled={working} onClick={() => act(async () => {
          const { data } = await api.get(`${path}/csv`, { responseType: "blob" });
          download(data, `warehouse-report-${report.id}.csv`);
        })}>Download CSV</button>
        {chartVisible && <button type="button" className={secondary} disabled={working}
          onClick={() => act(() => savePng(chartContainer.current, report))}>Download PNG</button>}
        <button type="button" className={secondary} disabled={working || disabled} onClick={() => {
          const name = window.prompt("Saved filter name", report.title)?.trim();
          if (!name) return;
          if (name.length > 100) { setError("Use a name of 100 characters or fewer."); return; }
          act(async () => {
            const { data } = await api.post(`${path}/save-filter`, { name });
            onSaved(data);
          });
        }}>Save filter</button>
      </div>
      {error && <p role="alert" className="text-sm text-red-800">{error}</p>}
    </section>
  );
}
