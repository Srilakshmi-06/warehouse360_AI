import Loader from "./Loader";
import { control, label, secondary } from "./recordUtils";

export function Records({ title, description, action, filters, state, children }) {
  return (
    <section className="space-y-5">
      <header className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">{title}</h1>
          <p className="mt-1 text-sm text-slate-600">{description}</p>
        </div>
        {action}
      </header>
      {state.error ? (
        <div role="alert" className="flex flex-wrap items-center gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">
          {state.error}
          <button type="button" className={secondary} onClick={state.refresh}>Retry</button>
        </div>
      ) : state.loading ? <Loader /> : (
        <>
          {filters && <div className="flex flex-wrap items-end gap-3">{filters}</div>}
          {children}
        </>
      )}
    </section>
  );
}

export function Filter({ title, value, onChange, options, type = "search" }) {
  return (
    <label className="w-full space-y-1 text-sm font-medium sm:w-auto sm:min-w-44">
      <span>{title}</span>
      {options ? (
        <select className={control} value={value} onChange={(event) => onChange(event.target.value)}>
          <option value="">All</option>
          {options.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
        </select>
      ) : <input className={control} type={type} value={value} onChange={(event) => onChange(event.target.value)} />}
    </label>
  );
}

export function RecordTable({ columns, rows, actions, empty }) {
  return (
    <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white shadow-sm">
      <table className="w-full text-left text-sm">
        <thead className="bg-slate-50 text-slate-600">
          <tr>
            {columns.map(([heading]) => <th scope="col" className="px-4 py-3 font-semibold" key={heading}>{heading}</th>)}
            {actions && <th scope="col" className="px-4 py-3 font-semibold">Actions</th>}
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-100">
          {rows.map((row) => (
            <tr key={row.id} className="align-top hover:bg-slate-50">
              {columns.map(([heading, field]) => (
                <td className="px-4 py-3" key={heading}>{typeof field === "function" ? field(row) : row[field] ?? "—"}</td>
              ))}
              {actions && <td className="px-4 py-3"><div className="flex flex-wrap gap-2">{actions(row)}</div></td>}
            </tr>
          ))}
          {!rows.length && (
            <tr><td className="p-8 text-center text-slate-600" colSpan={columns.length + Number(Boolean(actions))}>{empty}</td></tr>
          )}
        </tbody>
      </table>
    </div>
  );
}

export function Status({ value }) {
  return <span className="inline-flex rounded-full bg-blue-50 px-2.5 py-1 text-xs font-medium text-blue-800">{label(value)}</span>;
}
