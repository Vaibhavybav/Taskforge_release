import { FormEvent, useEffect, useRef, useState } from "react";

const API = import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080";
type Job = { id: string; name: string; type: string; status: string };
type HistoryItem = { id: string; jobId: string; state: string; error?: string; occurredAt: string };
type Stats = Record<string, number>;
type AuthResponse = { accessToken: string; user: { username: string; displayName: string } };

function scheduledTime(value: FormDataEntryValue | null): string | null {
  return typeof value === "string" && value.length > 0
    ? new Date(value).toISOString()
    : null;
}

function formatJobNotice(job: Job): string {
  const label =
    job.status === "COMPLETED"
      ? "Job completed"
      : job.status === "RUNNING"
        ? "Job running"
        : job.status === "SCHEDULED"
          ? "Job scheduled"
          : "Job queued";
  return `${label}: ${job.name} · ${job.status} · ${job.id.slice(0, 8)}`;
}

async function request<T>(path: string, options?: RequestInit): Promise<T> {
  const headers = new Headers(options?.headers);
  headers.set("Content-Type", "application/json");
  const token = sessionStorage.getItem("taskforge_token");
  if (token) headers.set("Authorization", `Bearer ${token}`);
  let response: Response;
  try {
    response = await fetch(`${API}${path}`, {
      ...options,
      headers,
      signal: options?.signal ?? AbortSignal.timeout(20000)
    });
  } catch (cause) {
    const reason = cause instanceof Error && cause.name === "TimeoutError"
      ? "The request timed out"
      : "The API could not be reached";
    throw new Error(`${reason} at ${API}${path}. Check that the TaskForge services are running.`);
  }
  if (!response.ok) {
    const body = await response.text();
    let detail = body;
    try {
      const parsed = JSON.parse(body) as { message?: string; error?: string };
      detail = parsed.message ?? parsed.error ?? body;
    } catch {
      // Keep the plain-text response when the server did not return JSON.
    }
    throw new Error(`Request failed (${response.status})${detail ? `: ${detail}` : ""}`);
  }
  return response.status === 204 ? (undefined as T) : response.json();
}

export default function App() {
  const [jobs, setJobs] = useState<Job[]>([]);
  const [stats, setStats] = useState<Stats>({});
  const [history, setHistory] = useState<HistoryItem[]>([]);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [trackedJobId, setTrackedJobId] = useState<string | null>(null);
  const [refreshing, setRefreshing] = useState(false);
  const [creating, setCreating] = useState(false);
  const [token, setToken] = useState(() => sessionStorage.getItem("taskforge_token") ?? "");
  const [authMode, setAuthMode] = useState<"login" | "register">("login");
  const dashboardRequest = useRef(0);

  const load = async () => {
    const requestId = ++dashboardRequest.current;
    setRefreshing(true);
    try {
      const [jobsResult, statsResult, historyResult] = await Promise.allSettled([
        request<Job[]>("/api/jobs"),
        request<Stats>("/api/monitoring/statistics"),
        request<HistoryItem[]>("/api/monitoring/history")
      ]);
      if (requestId !== dashboardRequest.current) return;
      const failures: string[] = [];
      if (jobsResult.status === "fulfilled") {
        setJobs(jobsResult.value);
      } else {
        failures.push(jobsResult.reason instanceof Error ? jobsResult.reason.message : "Unable to load jobs");
      }
      if (statsResult.status === "fulfilled") {
        setStats(statsResult.value);
      } else {
        failures.push(statsResult.reason instanceof Error ? statsResult.reason.message : "Unable to load statistics");
      }
      if (historyResult.status === "fulfilled") {
        setHistory(historyResult.value);
      } else {
        failures.push(historyResult.reason instanceof Error ? historyResult.reason.message : "Unable to load history");
      }
      setError(failures[0] ?? "");
    } finally {
      setRefreshing(false);
    }
  };

  useEffect(() => {
    if (!token) return;
    void load();
    const timer = window.setInterval(() => void load(), 5000);
    return () => window.clearInterval(timer);
  }, [token]);

  useEffect(() => {
    if (!trackedJobId) return;
    const tracked = jobs.find((job) => job.id === trackedJobId);
    if (!tracked) return;
    if (tracked.status === "FAILED") {
      setNotice("");
      setTrackedJobId(null);
      setError(`Job failed: ${tracked.name} · ${tracked.status} · ${tracked.id.slice(0, 8)}`);
      return;
    }
    setNotice(formatJobNotice(tracked));
  }, [jobs, trackedJobId]);

  const authenticate = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const registration = authMode === "register";
    try {
      const result = await request<AuthResponse>(`/api/users/auth/${registration ? "register" : "login"}`, {
        method: "POST",
        body: JSON.stringify(registration ? {
          username: data.get("username"),
          email: data.get("email"),
          displayName: data.get("displayName"),
          password: data.get("password")
        } : {
          usernameOrEmail: data.get("usernameOrEmail"),
          password: data.get("password")
        })
      });
      sessionStorage.setItem("taskforge_token", result.accessToken);
      setToken(result.accessToken);
      setError("");
      form.reset();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Sign-in failed");
    }
  };

  const signOut = () => {
    sessionStorage.removeItem("taskforge_token");
    setToken("");
    setJobs([]);
    setStats({});
    setHistory([]);
    setNotice("");
    setError("");
    setTrackedJobId(null);
  };

  const create = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    setCreating(true);
    setTrackedJobId(null);
    setNotice("Sending job to TaskForge…");
    setError("");
    try {
      const created = await request<Job>("/api/jobs", {
        method: "POST",
        body: JSON.stringify({
          name: data.get("name"),
          type: data.get("type"),
          payload: data.get("payload"),
          scheduledAt: scheduledTime(data.get("scheduledAt")),
          maxRetries: Number(data.get("maxRetries") ?? 0)
        })
      });
      // Invalidate any dashboard request that started before this job existed.
      dashboardRequest.current += 1;
      form.reset();
      setTrackedJobId(created.id);
      setJobs((current) => [created, ...current.filter((job) => job.id !== created.id)]);
      setNotice(formatJobNotice(created));
      setError("");
      // Show the successful create response immediately; refresh the rest of the
      // dashboard in the background so slow statistics/history cannot hide it.
      void load();
    } catch (cause) {
      setTrackedJobId(null);
      setNotice("");
      setError(cause instanceof Error ? cause.message : "Unable to create job");
    } finally {
      setCreating(false);
    }
  };

  if (!token) {
    return (
      <main className="auth-page">
        <form onSubmit={authenticate} className="panel auth-panel">
          <p className="eyebrow">TASKFORGE / ACCOUNT</p>
          <h1>{authMode === "register" ? "Create your account" : "Sign in to TaskForge"}</h1>
          {error && <div className="error">{error}</div>}
          {authMode === "register" ? <>
            <label>Username<input name="username" required maxLength={80} autoComplete="username" /></label>
            <label>Email<input name="email" type="email" required maxLength={254} autoComplete="email" /></label>
            <label>Display name<input name="displayName" required maxLength={120} autoComplete="name" /></label>
          </> : <label>Username or email<input name="usernameOrEmail" required autoComplete="username" /></label>}
          <label>Password<input name="password" type="password" required minLength={authMode === "register" ? 12 : undefined} maxLength={72} autoComplete={authMode === "register" ? "new-password" : "current-password"} /></label>
          <button className="primary" type="submit">{authMode === "register" ? "Create account" : "Sign in"}</button>
          <button type="button" onClick={() => { setAuthMode(authMode === "register" ? "login" : "register"); setError(""); }}>
            {authMode === "register" ? "Already have an account? Sign in" : "New to TaskForge? Create an account"}
          </button>
        </form>
      </main>
    );
  }

  return (
    <main>
      <header>
        <div>
          <p className="eyebrow">TASKFORGE / OPERATIONS</p>
          <h1>Background jobs, under control.</h1>
          <p className="subtitle">Schedule, execute and observe distributed work.</p>
        </div>
        <button
          className={`refresh-button${refreshing ? " is-refreshing" : ""}`}
          onClick={() => void load()}
          disabled={refreshing}
          aria-label="Refresh dashboard data"
        >
          <span aria-hidden="true">↻</span>
          {refreshing ? "Refreshing..." : "Refresh"}
        </button>
        <button onClick={signOut}>Sign out</button>
      </header>
      {notice && <div className="success" role="status">{notice}</div>}
      {error && <div className="error" role="alert">{error}</div>}
      <section className="stats">
        {["PENDING", "SCHEDULED", "RUNNING", "COMPLETED", "FAILED"].map((key) => (
          <article key={key}><span>{key}</span><strong>{stats[key] ?? 0}</strong></article>
        ))}
      </section>
      <section className="grid">
        <form onSubmit={create} className="panel">
          <h2>Create a job</h2>
          <label>Name<input name="name" required maxLength={120} placeholder="Nightly data sync" /></label>
          <label>Type<input name="type" required placeholder="HTTP or custom worker type" /></label>
          <label>Payload<textarea name="payload" required placeholder='{"target":"orders"}' /></label>
          <div className="row">
            <label>Run at<input name="scheduledAt" type="datetime-local" /></label>
            <label>Retries<input name="maxRetries" type="number" min="0" max="20" defaultValue="2" /></label>
          </div>
          <button className="primary" type="submit" disabled={creating}>
            <span aria-hidden="true">＋</span>
            {creating ? "Queueing..." : "Queue job"}
          </button>
        </form>
        <div className="panel">
          <div className="panel-title"><h2>Job queue</h2><span>{jobs.length} total</span></div>
          {jobs.map((job) => (
            <div className="job" key={job.id}>
              <div><b>{job.name}</b><small>{job.type} · {job.id.slice(0, 8)}</small></div>
              <span className={`status ${job.status.toLowerCase()}`}>{job.status}</span>
            </div>
          ))}
          {jobs.length === 0 && <p className="empty">No jobs yet. Create the first one.</p>}
        </div>
      </section>
      <section className="panel history-panel">
        <div className="panel-title"><h2>Recent executions</h2><span>{history.length} events</span></div>
        {history.slice(0, 8).map((item) => (
          <div className="history-item" key={item.id}>
            <div><b>{item.jobId.slice(0, 8)}</b><small>{new Date(item.occurredAt).toLocaleString()}</small></div>
            <div className="history-result"><span className={`status ${item.state.toLowerCase()}`}>{item.state}</span>{item.error && <small>{item.error}</small>}</div>
          </div>
        ))}
        {history.length === 0 && <p className="empty">Execution history will appear here.</p>}
      </section>
    </main>
  );
}
