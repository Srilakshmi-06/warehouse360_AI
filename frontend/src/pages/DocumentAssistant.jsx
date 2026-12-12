import { lazy, Suspense, useEffect, useRef, useState } from "react";
import { ArrowUp, Bot, Ellipsis, History, MessageSquare, Pencil, Plus, Trash2, X } from "lucide-react";
import { useSearchParams } from "react-router-dom";
import api from "../services/api";
import { apiError, control, primary, secondary } from "../components/recordUtils";
const AssistantReport = lazy(() => import("../components/AssistantReport"));

const endpoint = "/assistant/conversations";
const iconButton = "rounded-lg p-2 text-slate-600 hover:bg-slate-100 disabled:opacity-50";
const examples = [
  "How many Dell laptops are available in Chennai?",
  "Which products are low in Chennai?",
  "What should I check before dispatching a transfer?",
];

function groupChats(chats, today) {
  const start = new Date(today);
  start.setHours(0, 0, 0, 0);
  const week = new Date(start);
  week.setDate(week.getDate() - 6);
  const groups = { Today: [], "Previous 7 days": [], Older: [] };
  for (const chat of chats) {
    const date = new Date(chat.updatedAt);
    groups[date >= start ? "Today" : date >= week ? "Previous 7 days" : "Older"].push(chat);
  }
  return Object.entries(groups).filter(([, items]) => items.length);
}

function sourceUrl(document, page) {
  const base = api.defaults.baseURL.replace(/\/$/, "");
  return `${base}/assistant/documents/${encodeURIComponent(document)}#page=${page}`;
}

function Message({ message, chatId, onSaved, disabled }) {
  const user = message.role === "user";
  const content = user ? message.text : message.text.split(/(\*\*[^*\n]+\*\*)/g)
    .map((part, index) => index % 2 ? <strong key={index}>{part.slice(2, -2)}</strong> : part);
  return (
    <article className={user ? "flex justify-end" : "flex items-start gap-3"}>
      {!user && <span className="flex size-8 shrink-0 items-center justify-center rounded-lg bg-blue-100 text-blue-800"><Bot size={17} /></span>}
      <div className={user ? "max-w-[85%] rounded-2xl rounded-tr-md bg-blue-50 px-4 py-3" : "min-w-0 flex-1 space-y-2"}>
        <h3 className={user ? "sr-only" : "text-sm font-semibold text-slate-900"}>{user ? "You" : "Warehouse Assistant"}</h3>
        <p className="whitespace-pre-wrap break-words text-[15px] leading-7 text-slate-800">{content}</p>
        {message.sources?.length > 0 && (
          <ul aria-label="Sources" className="flex flex-wrap gap-2 pt-1">
            {message.sources.map(({ document, page }) => (
              <li key={JSON.stringify([document, page])}>
                <a className="inline-flex max-w-full break-all rounded-lg bg-slate-100 px-2.5 py-1 text-xs text-blue-800 hover:underline"
                  href={sourceUrl(document, page)} target="_blank" rel="noreferrer">
                  {document}, p. {page}
                </a>
              </li>
            ))}
          </ul>
        )}
        {message.reports?.length > 0 && <Suspense fallback={<p role="status">Loading report…</p>}>
          {message.reports.map((report) => <AssistantReport key={report.id} report={report} chatId={chatId}
            messageId={message.id} onSaved={onSaved} disabled={disabled} />)}
        </Suspense>}
      </div>
    </article>
  );
}

export default function DocumentAssistant() {
  const [params, setParams] = useSearchParams();
  const selected = params.get("chat");
  const [chats, setChats] = useState([]);
  const [filters, setFilters] = useState([]);
  const [view, setView] = useState(null);
  const [question, setQuestion] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState("");
  const [loadingHistory, setLoadingHistory] = useState(true);
  const [sending, setSending] = useState("");
  const [rename, setRename] = useState(null);
  const [actionsFor, setActionsFor] = useState(null);
  const [historyOpen, setHistoryOpen] = useState(false);
  const [today] = useState(() => new Date());
  const transcript = useRef(null);
  const composer = useRef(null);
  const operationInProgress = useRef(false);
  const active = view && String(view.conversation.id) === selected ? view : null;
  const opening = Boolean(selected && !active && !error);
  const locked = Boolean(opening || busy);

  useEffect(() => {
    const request = new AbortController();
    api.get(endpoint, { signal: request.signal })
      .then(({ data }) => setChats(data))
      .catch((failure) => {
        if (!request.signal.aborted) setError(apiError(failure));
      })
      .finally(() => {
        if (!request.signal.aborted) setLoadingHistory(false);
      });
    api.get(`${endpoint}/saved-filters`, { signal: request.signal })
      .then(({ data }) => setFilters(data))
      .catch((failure) => {
        if (!request.signal.aborted) setError(apiError(failure));
      });
    return () => request.abort();
  }, []);

  useEffect(() => {
    if (!selected || active) return;
    const request = new AbortController();
    api.get(`${endpoint}/${selected}`, { signal: request.signal })
      .then(({ data }) => setView(data))
      .catch((failure) => {
        if (!request.signal.aborted) setError(apiError(failure));
      });
    return () => request.abort();
  }, [selected, active]);

  useEffect(() => {
    if (transcript.current) transcript.current.scrollTop = transcript.current.scrollHeight;
  }, [active, sending]);

  function pick(id) {
    setActionsFor(null);
    setError("");
    setRename(null);
    setQuestion("");
    setHistoryOpen(false);
    setParams(id ? { chat: id } : {});
  }

  function remember(data) {
    setView(data);
    setChats((list) => [data.conversation, ...list.filter(({ id }) => id !== data.conversation.id)]);
  }

  async function run(status, work) {
    if (locked || operationInProgress.current) return;
    operationInProgress.current = true;
    setBusy(status);
    setError("");
    try {
      await work();
    } catch (failure) {
      setError(apiError(failure));
      if (active && failure.response?.status === 409) {
        try {
          const { data } = await api.get(`${endpoint}/${active.conversation.id}`);
          setView(data);
        } catch {
          // Keep the visible conversation and the original error.
        }
      }
    } finally {
      operationInProgress.current = false;
      setBusy("");
    }
  }

  function send(event) {
    event.preventDefault();
    const text = question.trim();
    if (!text || (selected && !active)) return;
    run("Checking your question…", async () => {
      setSending(text);
      setQuestion("");
      try {
        let id = active?.conversation.id;
        if (!id) {
          const { data } = await api.post(endpoint);
          id = data.conversation.id;
          remember(data);
          setParams({ chat: id }, { replace: true });
        }
        const { data } = await api.post(`${endpoint}/${id}/messages`, { question: text });
        remember(data);
      } catch (failure) {
        setQuestion(text);
        throw failure;
      } finally {
        setSending("");
      }
    });
  }

  function saveTitle(event) {
    event.preventDefault();
    if (!rename?.trim()) return;
    run("Renaming chat…", async () => {
      const { data } = await api.patch(`${endpoint}/${selected}`, { title: rename.trim() });
      setView((current) => ({ ...current, conversation: data }));
      setChats((list) => list.map((chat) => chat.id === data.id ? data : chat));
      setRename(null);
    });
  }

  function startRename(chat) {
    if (String(chat.id) !== selected) pick(chat.id);
    setActionsFor(null);
    setHistoryOpen(false);
    setRename(chat.title);
  }

  function remove(chat) {
    if (locked) return;
    setActionsFor(null);
    if (!window.confirm(`Delete “${chat.title}” and all its messages?`)) return;
    run("Deleting chat…", async () => {
      await api.delete(`${endpoint}/${chat.id}`);
      setChats((list) => list.filter(({ id }) => id !== chat.id));
      if (String(chat.id) === selected) {
        setView(null);
        pick(null);
      }
    });
  }

  function confirm() {
    run("Confirming action…", async () => {
      const { data } = await api.post(`${endpoint}/${selected}/confirm`, { token: active.pending.token });
      remember(data);
    });
  }

  function cancel() {
    run("Canceling action…", async () => {
      const { data } = await api.post(`${endpoint}/${selected}/cancel`, { token: active.pending.token });
      remember(data);
    });
  }

  function rerun(filterId) {
    setHistoryOpen(false);
    run("Generating new report…", async () => {
      let id = active?.conversation.id;
      if (!id) {
        const { data } = await api.post(endpoint);
        id = data.conversation.id;
        remember(data);
        setParams({ chat: id }, { replace: true });
      }
      const { data } = await api.post(`${endpoint}/${id}/saved-filters/${filterId}/run`);
      remember(data);
    });
  }

  function deleteFilter(filterId) {
    run("Removing saved filter…", async () => {
      await api.delete(`${endpoint}/saved-filters/${filterId}`);
      setFilters((items) => items.filter((item) => item.id !== filterId));
    });
  }

  return (
    <section className="relative flex h-full min-h-0 overflow-hidden bg-white" aria-label="AI Warehouse Assistant">
      {historyOpen && <button type="button" aria-label="Close chat history" onClick={() => setHistoryOpen(false)}
        className="absolute inset-0 z-10 bg-slate-900/30 xl:hidden" />}
      <aside aria-label="Chat history" className={`${historyOpen ? "flex" : "hidden"} absolute inset-y-0 left-0 z-20 w-64 shrink-0 flex-col border-r border-slate-200 bg-slate-50 xl:static xl:flex`}>
        <div className="space-y-4 p-4">
          <button type="button" disabled={Boolean(busy)} onClick={() => pick(null)}
            className="flex w-full items-center gap-2 rounded-xl border border-blue-200 bg-white px-3 py-2.5 text-sm font-semibold text-blue-800 hover:bg-blue-50 disabled:opacity-50">
            <Plus size={18} /> New chat
          </button>
          <h2 className="px-2 text-sm font-semibold text-slate-800">Chat history</h2>
        </div>
        <nav aria-label="Saved conversations" className="min-h-0 flex-1 space-y-4 overflow-y-auto px-3 pb-4">
          {filters.length > 0 && <div className="space-y-1">
            <h3 className="px-2 text-xs font-medium text-slate-500">Saved report filters</h3>
            <ul>
              {filters.map((filter) => <li key={filter.id} className="flex items-center gap-1">
                <button type="button" className="min-w-0 flex-1 truncate rounded-lg px-2 py-2 text-left text-sm text-blue-800 hover:bg-blue-100"
                  title={`Rerun ${filter.name}`} disabled={locked} onClick={() => rerun(filter.id)}>{filter.name}</button>
                <button type="button" className={iconButton} disabled={locked} aria-label={`Remove filter ${filter.name}`}
                  onClick={() => deleteFilter(filter.id)}><X size={14} /></button>
              </li>)}
            </ul>
          </div>}
          {loadingHistory && <p className="px-2 text-sm text-slate-500">Loading chats…</p>}
          {!loadingHistory && !chats.length && <p className="px-2 text-sm text-slate-500">No conversations yet.</p>}
          {groupChats(chats, today).map(([label, items]) => (
            <div key={label} className="space-y-1">
              <h3 className="px-2 text-xs font-medium text-slate-500">{label}</h3>
              <ul>
                {items.map(({ id, title }) => {
                  const current = String(id) === selected;
                  return (
                    <li key={id} onBlur={(event) => {
                      if (!event.currentTarget.contains(event.relatedTarget)) {
                        setActionsFor((openId) => openId === id ? null : openId);
                      }
                    }}>
                      <div className={`flex items-center rounded-lg ${current ? "bg-blue-100 text-blue-900" : "text-slate-700 hover:bg-slate-200/70"}`}>
                        <button type="button" disabled={Boolean(busy)} onClick={() => pick(id)}
                          aria-current={current ? "page" : undefined} title={title}
                          className={`flex min-w-0 flex-1 items-center gap-2 rounded-lg px-2.5 py-2 text-left text-sm ${current ? "font-semibold" : ""}`}>
                          <MessageSquare size={15} className="shrink-0" />
                          <span className="truncate">{title}</span>
                        </button>
                        <button type="button" className={iconButton} disabled={locked}
                          aria-label={`Options for ${title}`} aria-expanded={actionsFor === id}
                          onClick={() => setActionsFor(actionsFor === id ? null : id)}
                          onKeyDown={(event) => {
                            if (event.key === "Escape") setActionsFor(null);
                          }}><Ellipsis size={17} /></button>
                      </div>
                      {actionsFor === id && (
                        <div className="ml-5 mt-1 rounded-lg border border-slate-200 bg-white p-1 shadow-sm">
                          <button type="button" onClick={() => startRename({ id, title })}
                            className="flex w-full items-center gap-2 rounded-md px-3 py-2 text-left text-sm text-slate-700 hover:bg-slate-100">
                            <Pencil size={15} /> Rename
                          </button>
                          <button type="button" onClick={() => remove({ id, title })}
                            className="flex w-full items-center gap-2 rounded-md px-3 py-2 text-left text-sm text-red-700 hover:bg-red-50">
                            <Trash2 size={15} /> Delete
                          </button>
                        </div>
                      )}
                    </li>
                  );
                })}
              </ul>
            </div>
          ))}
        </nav>
      </aside>

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="flex min-h-14 shrink-0 items-center gap-2 border-b border-slate-100 px-3 sm:px-6">
          <button type="button" aria-label="Open chat history" aria-expanded={historyOpen} onClick={() => setHistoryOpen(true)}
            className={`${iconButton} xl:hidden`}><History size={19} /></button>
          {rename !== null && active ? (
            <form className="flex min-w-0 flex-1 items-center gap-2" onSubmit={saveTitle}>
              <input className={control} aria-label="Chat title" maxLength={160} required
                value={rename} onChange={(event) => setRename(event.target.value)} />
              <button className={primary} disabled={locked} type="submit">Save</button>
              <button className={iconButton} disabled={locked} type="button" aria-label="Cancel rename"
                onClick={() => setRename(null)}><X size={17} /></button>
            </form>
          ) : (
            <>
              <h1 className="min-w-0 flex-1 truncate text-sm font-semibold text-slate-900">{active?.conversation.title || "New chat"}</h1>
              {active && <>
                <button type="button" title="Rename chat" aria-label="Rename chat" className={iconButton} disabled={locked}
                  onClick={() => setRename(active.conversation.title)}><Pencil size={17} /></button>
                <button type="button" title="Delete chat" aria-label="Delete chat" className={iconButton} disabled={locked}
                  onClick={() => remove(active.conversation)}><Trash2 size={17} /></button>
              </>}
            </>
          )}
        </header>

        <div ref={transcript} className="min-h-0 flex-1 overflow-y-auto px-4 sm:px-8">
          <div className="mx-auto flex min-h-full max-w-3xl flex-col justify-center gap-7 py-6 sm:py-8">
            {!selected && !sending && (
              <div className="mx-auto w-full max-w-lg space-y-5">
                <div className="flex items-center gap-3">
                  <span className="rounded-xl bg-blue-100 p-2.5 text-blue-800"><Bot size={23} /></span>
                  <h2 className="text-xl font-semibold tracking-tight text-slate-900 sm:text-2xl">What can I help you with?</h2>
                </div>
                <div className="flex flex-wrap gap-2">
                  {examples.map((example) => (
                    <button type="button" key={example}
                      className="rounded-xl border border-slate-200 px-3 py-2 text-left text-sm text-slate-700 hover:bg-blue-50 hover:text-blue-900"
                      onClick={() => { setQuestion(example); composer.current?.focus(); }}>{example}</button>
                  ))}
                </div>
              </div>
            )}
            {(active || sending) && (
              <div className="mb-auto space-y-7" aria-label="Conversation" role="log">
                {active?.messages.map((message) => <Message key={message.id} message={message} chatId={selected}
                  disabled={locked} onSaved={(filter) => setFilters((items) => [filter, ...items])} />)}
                {sending && <Message message={{ role: "user", text: sending }} />}
                {active?.pending && !sending && (
                  <aside aria-label="Action confirmation" className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-amber-300 bg-amber-50 p-4">
                    <div>
                      <h3 className="font-semibold capitalize text-slate-900">{active.pending.action}</h3>
                      <p className="text-sm text-slate-700">{active.pending.details}</p>
                      <p className="text-xs text-slate-600">Expires at {new Date(active.pending.expiresAt).toLocaleTimeString()}.</p>
                    </div>
                    <div className="flex gap-2">
                      <button type="button" className={secondary} disabled={locked} onClick={cancel}>Cancel</button>
                      <button type="button" className={primary} disabled={locked} onClick={confirm}>Confirm</button>
                    </div>
                  </aside>
                )}
              </div>
            )}
            {(opening || busy) && <p role="status" className="text-sm text-slate-600">{busy || "Opening chat…"}</p>}
            {error && <p role="alert" className="rounded-xl border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>}
          </div>
        </div>

        <form onSubmit={send} className="shrink-0 border-t border-slate-100 bg-white px-4 py-3 sm:px-8">
          <div className="mx-auto flex max-w-3xl items-end gap-2 rounded-2xl border border-slate-200 bg-slate-50 p-2.5 focus-within:border-blue-400">
            <textarea ref={composer} value={question} onChange={(event) => setQuestion(event.target.value)}
              disabled={locked || Boolean(selected && !active)} aria-label="Message Warehouse Assistant"
              required maxLength={600} rows={2} placeholder="Ask about inventory, transfers, or warehouse procedures"
              className="min-w-0 flex-1 resize-none rounded-lg bg-transparent px-2 py-1.5 text-sm text-slate-900 outline-none"
              onKeyDown={(event) => {
                if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing) {
                  event.preventDefault();
                  if (question.trim()) event.currentTarget.form.requestSubmit();
                }
              }} />
            <button type="submit" aria-label="Send message" disabled={locked || !question.trim()}
              className="flex size-9 shrink-0 items-center justify-center rounded-xl bg-blue-700 text-white hover:bg-blue-800 disabled:bg-slate-200 disabled:text-slate-500">
              <ArrowUp size={20} />
            </button>
          </div>
        </form>
      </div>
    </section>
  );
}
