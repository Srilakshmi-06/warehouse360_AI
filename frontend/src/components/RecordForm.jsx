import { useEffect, useRef, useState } from "react";
import toast from "react-hot-toast";
import { apiError, control, primary, secondary } from "./recordUtils";

export default function RecordForm({ title, fields, initial = {}, onSave, onClose, onSaved, message, submitLabel = "Save", children }) {
  const dialog = useRef(null);
  const saving = useRef(false);
  const [values, setValues] = useState(() => Object.fromEntries(
    fields.map(({ name, defaultValue }) => [name, initial[name] ?? defaultValue ?? ""]),
  ));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    const element = dialog.current;
    element.showModal();
    return () => element.close();
  }, []);

  async function submit(event) {
    event.preventDefault();
    if (saving.current) return;
    saving.current = true;
    setBusy(true);
    setError("");
    const payload = Object.fromEntries(fields.map(({ name, numeric, optional }) => {
      const value = String(values[name]).trim();
      return [name, optional && !value ? null : numeric && value !== "" ? Number(value) : value];
    }));
    try {
      await onSave(payload);
    } catch (requestError) {
      setError(apiError(requestError));
      saving.current = false;
      setBusy(false);
      return;
    }
    toast.success(message);
    onClose();
    void onSaved();
  }

  return (
    <dialog ref={dialog} aria-labelledby="record-form-title" onCancel={(event) => {
      event.preventDefault();
      if (!saving.current) onClose();
    }} className="m-auto max-h-[90vh] w-[calc(100%-2rem)] max-w-lg overflow-y-auto rounded-2xl bg-white p-6 shadow-xl backdrop:bg-slate-950/55">
      <h2 id="record-form-title" className="mb-4 text-xl font-bold">{title}</h2>
      <form onSubmit={submit} className="space-y-4">
        {children}
        {fields.map(({ name, title: fieldTitle, options, type, optional, numeric, defaultValue: _defaultValue, ...attributes }) => {
          const props = {
            ...attributes, name, className: control, required: !optional, value: values[name],
            onChange: (event) => setValues({ ...values, [name]: event.target.value }),
          };
          return (
            <label key={name} className="block space-y-1 text-sm font-medium">
              <span>{fieldTitle}</span>
              {options ? (
                <select {...props}>
                  <option value="">Select {fieldTitle.toLowerCase()}</option>
                  {options.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
                </select>
              ) : type === "textarea" ? <textarea {...props} rows={3} /> : <input {...props} type={type || (numeric ? "number" : "text")} />}
            </label>
          );
        })}
        {error && <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-800">{error}</p>}
        <div className="flex justify-end gap-2 pt-2">
          <button type="button" className={secondary} disabled={busy} onClick={onClose}>Close</button>
          <button type="submit" className={primary} disabled={busy}>{busy ? "Saving…" : submitLabel}</button>
        </div>
      </form>
    </dialog>
  );
}
