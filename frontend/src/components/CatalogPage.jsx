import { useState } from "react";
import { useAuth } from "../authContext";
import RecordForm from "./RecordForm";
import { Filter, Records, RecordTable } from "./Records";
import { matches, primary, secondary, useRecords } from "./recordUtils";

export default function CatalogPage({ title, itemName, description, fields, columns, searchFields, filters, list, create, update, remove }) {
  const { isAdmin } = useAuth();
  const state = useRecords(list);
  const [rows = []] = state.data;
  const [query, setQuery] = useState("");
  const [selected, setSelected] = useState({});
  const [editor, setEditor] = useState(null);
  const [deleting, setDeleting] = useState(null);
  const visibleRows = rows.filter((row) =>
    matches(query, ...searchFields.map((key) => row[key])) &&
    filters.every(({ name }) => !selected[name] || selected[name] === row[name]),
  );

  return (
    <Records title={title} description={description} state={state}
      action={isAdmin && <button type="button" className={primary} disabled={state.loading || Boolean(state.error)} onClick={() => setEditor({})}>Add {itemName}</button>}
      filters={<>
        <Filter title={`Search ${title.toLowerCase()}`} value={query} onChange={setQuery} />
        {filters.map(({ name, title: filterTitle, options }) => (
          <Filter key={name} title={filterTitle} options={options} value={selected[name] || ""}
            onChange={(value) => setSelected({ ...selected, [name]: value })} />
        ))}
      </>}>
      <RecordTable columns={columns} rows={visibleRows} empty={`No ${title.toLowerCase()} found.`} actions={isAdmin ? (row) => (
        <>
          <button type="button" className={secondary} onClick={() => setEditor(row)}>Edit</button>
          <button type="button" className={`${secondary} text-red-700`} onClick={() => setDeleting(row)}>Delete</button>
        </>
      ) : undefined} />
      {editor && <RecordForm title={`${editor.id ? "Edit" : "Add"} ${itemName}`} fields={fields} initial={editor}
        onSave={(data) => editor.id ? update(editor.id, data) : create(data)}
        onClose={() => setEditor(null)} onSaved={state.refresh} message={`${title.slice(0, -1)} saved.`} />}
      {deleting && <RecordForm title={`Delete ${itemName}`} fields={[]} submitLabel="Delete"
        onSave={() => remove(deleting.id)} onClose={() => setDeleting(null)} onSaved={state.refresh}
        message={`${title.slice(0, -1)} deleted.`}>
        <p className="text-sm text-slate-700">Delete <strong>{deleting.name}</strong>?</p>
      </RecordForm>}
    </Records>
  );
}
