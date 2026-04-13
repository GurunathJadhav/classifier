import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useWebSocket } from './hooks/useWebSocket';
import LiveResultFeed from './components/LiveResultFeed';
import BatchProgressBar from './components/BatchProgressBar';
import ReviewPage from './components/ReviewPage';
import QueueOverview from './components/QueueOverview';
import PacketFeed from './components/PacketFeed';

const apiBase = import.meta.env.VITE_API_BASE || 'http://localhost:8080/api/v1';

class ErrorBoundary extends React.Component {
  constructor(props) {
    super(props);
    this.state = { error: null };
  }

  static getDerivedStateFromError(error) {
    return { error };
  }

  componentDidCatch(error) {
    console.error('UI crash:', error);
  }

  render() {
    if (this.state.error) {
      return (
        <div className="app-shell">
          <header className="hero">
            <div>
              <p className="hero-kicker">Document Classification System</p>
              <h1>Frontend Error</h1>
              <p className="hero-subtitle">
                The operations dashboard failed to render. Check the console for details.
              </p>
            </div>
          </header>
        </div>
      );
    }
    return this.props.children;
  }
}

function DashboardApp() {
  const [results, setResults] = useState([]);
  const [reviewResults, setReviewResults] = useState([]);
  const [packets, setPackets] = useState([]);
  const [queues, setQueues] = useState([]);
  const [connected, setConnected] = useState(false);
  const [query, setQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [activeTab, setActiveTab] = useState('dashboard');
  const [approving, setApproving] = useState({});
  const [actionErrors, setActionErrors] = useState({});

  const refreshResults = useCallback(() => {
    fetch(`${apiBase}/results?limit=80`)
      .then((res) => res.json())
      .then((data) => setResults(Array.isArray(data) ? data : []))
      .catch(() => setResults([]));
  }, []);

  const refreshReviewQueue = useCallback(() => {
    fetch(`${apiBase}/review-queue?limit=50`)
      .then((res) => res.json())
      .then((data) => setReviewResults(Array.isArray(data) ? data : []))
      .catch(() => setReviewResults([]));
  }, []);

  const refreshPackets = useCallback(() => {
    fetch(`${apiBase}/packets?limit=20`)
      .then((res) => res.json())
      .then((data) => setPackets(Array.isArray(data) ? data : []))
      .catch(() => setPackets([]));
  }, []);

  const refreshQueues = useCallback(() => {
    fetch(`${apiBase}/queues`)
      .then((res) => res.json())
      .then((data) => setQueues(Array.isArray(data) ? data : []))
      .catch(() => setQueues([]));
  }, []);

  const refreshDashboard = useCallback(() => {
    refreshResults();
    refreshReviewQueue();
    refreshPackets();
    refreshQueues();
  }, [refreshResults, refreshReviewQueue, refreshPackets, refreshQueues]);

  const approveReview = useCallback(async (jobId, documentType, reviewedBy) => {
    if (!jobId) return;
    setApproving((prev) => ({ ...prev, [jobId]: true }));
    try {
      const response = await fetch(`${apiBase}/review-queue/${jobId}/approve`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ documentType, reviewedBy })
      });
      if (!response.ok) {
        const message = await response.text();
        throw new Error(message || 'Approve failed');
      }
      const updated = await response.json();
      if (updated?.jobId) {
        setResults((prev) => [updated, ...prev.filter((item) => item.jobId !== updated.jobId)]);
      }
      setReviewResults((prev) => prev.filter((item) => item.jobId !== jobId));
      setActionErrors((prev) => {
        const next = { ...prev };
        delete next[jobId];
        return next;
      });
      refreshPackets();
      refreshQueues();
    } catch (error) {
      console.error('Approve failed', error);
      setActionErrors((prev) => ({ ...prev, [jobId]: error.message || 'Approve failed' }));
    } finally {
      setApproving((prev) => {
        const next = { ...prev };
        delete next[jobId];
        return next;
      });
    }
  }, [refreshPackets, refreshQueues]);

  const rejectReview = useCallback(async (jobId, reason, reviewedBy) => {
    if (!jobId) return;
    setApproving((prev) => ({ ...prev, [jobId]: true }));
    try {
      const response = await fetch(`${apiBase}/review-queue/${jobId}/reject`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ reason, reviewedBy })
      });
      if (!response.ok) {
        const message = await response.text();
        throw new Error(message || 'Reject failed');
      }
      const updated = await response.json();
      if (updated?.jobId) {
        setResults((prev) => [updated, ...prev.filter((item) => item.jobId !== updated.jobId)]);
      }
      setReviewResults((prev) => prev.filter((item) => item.jobId !== jobId));
      setActionErrors((prev) => {
        const next = { ...prev };
        delete next[jobId];
        return next;
      });
      refreshPackets();
      refreshQueues();
    } catch (error) {
      console.error('Reject failed', error);
      setActionErrors((prev) => ({ ...prev, [jobId]: error.message || 'Reject failed' }));
    } finally {
      setApproving((prev) => {
        const next = { ...prev };
        delete next[jobId];
        return next;
      });
    }
  }, [refreshPackets, refreshQueues]);

  const handleMessage = useCallback((payload) => {
    if (!payload) return;
    setResults((prev) => {
      const next = [payload, ...prev.filter((item) => item.jobId !== payload.jobId)];
      return next.slice(0, 200);
    });
    refreshReviewQueue();
    refreshPackets();
    refreshQueues();
  }, [refreshPackets, refreshQueues, refreshReviewQueue]);

  useWebSocket({
    onMessage: handleMessage,
    onStatusChange: setConnected
  });

  useEffect(() => {
    refreshDashboard();
    const intervalId = window.setInterval(() => {
      refreshPackets();
      refreshQueues();
      refreshReviewQueue();
    }, 6000);
    return () => window.clearInterval(intervalId);
  }, [refreshDashboard, refreshPackets, refreshQueues, refreshReviewQueue]);

  const stats = useMemo(() => {
    const total = results.length;
    const completed = results.filter((r) => r.status === 'COMPLETED').length;
    const review = results.filter((r) => r.status === 'REVIEW_REQUIRED').length;
    const exception = results.filter((r) => r.status === 'EXCEPTION').length;
    const failed = results.filter((r) => r.status === 'FAILED' || r.status === 'REJECTED').length;
    const processing = Math.max(0, total - completed - review - exception - failed);
    const avgRouting = total
      ? results.reduce((sum, item) => sum + (item.routingScore || 0), 0) / total
      : 0;
    return { total, completed, review, exception, failed, processing, avgRouting };
  }, [results]);

  const queueMap = useMemo(
    () => Object.fromEntries(queues.map((item) => [item.queueName, item])),
    [queues]
  );

  const filteredResults = useMemo(() => {
    return results.filter((result) => {
      const matchesQuery = query
        ? `${result.fileName || ''} ${result.documentType || ''} ${result.packetName || ''}`
            .toLowerCase()
            .includes(query.toLowerCase())
        : true;
      const matchesStatus = statusFilter === 'ALL' ? true : result.status === statusFilter;
      return matchesQuery && matchesStatus;
    });
  }, [results, query, statusFilter]);

  const recentActivity = filteredResults.slice(0, 5);

  return (
    <div className="app-shell">
      <div className="app-layout">
        <aside className="sidebar">
          <div className="sidebar-brand">
            <p>Document Classifier</p>
            <h2>Packet Ops Console</h2>
          </div>
          <nav className="sidebar-nav">
            <button
              className={`sidebar-link ${activeTab === 'dashboard' ? 'sidebar-active' : ''}`}
              type="button"
              onClick={() => setActiveTab('dashboard')}
            >
              <span>Overview</span>
              <small>Packets, queues, and live routing</small>
            </button>
            <button
              className={`sidebar-link ${activeTab === 'review' ? 'sidebar-active' : ''}`}
              type="button"
              onClick={() => setActiveTab('review')}
            >
              <span>Human Queue</span>
              <small>{reviewResults.length} documents waiting</small>
            </button>
          </nav>
          <div className="sidebar-card">
            <p>Socket</p>
            <h3>{connected ? 'Live' : 'Reconnecting'}</h3>
            <span>{stats.processing} documents still moving through queues</span>
          </div>
          <div className="sidebar-card accent">
            <p>Avg Routing</p>
            <h3>{stats.total ? `${(stats.avgRouting * 100).toFixed(1)}%` : '—'}</h3>
            <span>Based on OCR and classification confidence</span>
          </div>
          <div className="sidebar-card">
            <p>Bucket</p>
            <h3>document-intake-classifier</h3>
            <span>incoming/ to processed/ or error/</span>
          </div>
        </aside>

        <main className="main-panel">
          <header className="hero">
            <div>
              <p className="hero-kicker">Queue-Driven Packet Intake</p>
              <h1>Zip Packet Classification Pipeline</h1>
              <p className="hero-subtitle">
                Upload packet zips into <strong>incoming/</strong>. The backend unpacks PDFs, renders them to
                images for Textract OCR, classifies them with expanded keyword rules, and routes each document
                into AI, human, or exception queues.
              </p>
            </div>
            <div className={`status-pill ${connected ? 'status-online' : 'status-offline'}`}>
              {connected ? 'Live document events active' : 'Waiting for websocket'}
            </div>
          </header>

          <section className="pipeline-bar">
            <div className="pipeline-segment">
              <p>Packets</p>
              <strong>{packets.length}</strong>
              <span>Latest packet batches</span>
            </div>
            <div className="pipeline-segment">
              <p>Intake Queue</p>
              <strong>{queueMap['document-intake']?.visibleMessages ?? 0}</strong>
              <span>Incoming zips</span>
            </div>
            <div className="pipeline-segment">
              <p>Classification Queue</p>
              <strong>{queueMap['document-classification']?.visibleMessages ?? 0}</strong>
              <span>OCR + document typing</span>
            </div>
            <div className="pipeline-segment">
              <p>Human Queue</p>
              <strong>{queueMap['human-review']?.visibleMessages ?? 0}</strong>
              <span>Manual review path</span>
            </div>
            <div className="pipeline-segment">
              <p>Exception Queue</p>
              <strong>{queueMap.exception?.visibleMessages ?? 0}</strong>
              <span>Low-confidence items</span>
            </div>
          </section>

          {activeTab === 'dashboard' ? (
            <>
              <BatchProgressBar
                total={stats.total}
                completed={stats.completed}
                review={stats.review}
                exception={stats.exception}
                failed={stats.failed}
              />

              <section className="controls">
                <div className="search-block">
                  <label htmlFor="search">Search Documents</label>
                  <input
                    id="search"
                    type="text"
                    placeholder="Search by file, type, or packet"
                    value={query}
                    onChange={(event) => setQuery(event.target.value)}
                  />
                </div>
                <div className="filter-pill">
                  <span>Status Filter</span>
                  <select value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}>
                    <option value="ALL">ALL</option>
                    <option value="COMPLETED">COMPLETED</option>
                    <option value="REVIEW_REQUIRED">REVIEW_REQUIRED</option>
                    <option value="EXCEPTION">EXCEPTION</option>
                    <option value="FAILED">FAILED</option>
                    <option value="REJECTED">REJECTED</option>
                    <option value="QUEUED_FOR_CLASSIFICATION">QUEUED_FOR_CLASSIFICATION</option>
                    <option value="QUEUED_FOR_AI">QUEUED_FOR_AI</option>
                    <option value="CLASSIFYING">CLASSIFYING</option>
                  </select>
                </div>
                <button className="ghost-button" type="button" onClick={refreshDashboard}>
                  Refresh
                </button>
              </section>

              <section className="status-strip">
                <div>
                  <p>Total Docs</p>
                  <strong>{stats.total}</strong>
                </div>
                <div>
                  <p>Completed</p>
                  <strong>{stats.completed}</strong>
                </div>
                <div>
                  <p>Review</p>
                  <strong>{stats.review}</strong>
                </div>
                <div>
                  <p>Exception</p>
                  <strong>{stats.exception + stats.failed}</strong>
                </div>
              </section>

              <section className="dashboard-grid">
                <div className="dashboard-panel">
                  <div className="panel-head">
                    <h3>Queue Overview</h3>
                    <p>Visible and in-flight message counts from SQS.</p>
                  </div>
                  <QueueOverview queues={queues} />
                </div>

                <div className="dashboard-panel">
                  <div className="panel-head">
                    <h3>Packet Progress</h3>
                    <p>Per-zip progress across unpacking, routing, review, and completion.</p>
                  </div>
                  <PacketFeed packets={packets} />
                </div>
              </section>

              <section className="results-layout">
                <div>
                  <LiveResultFeed results={filteredResults} />
                </div>

                <aside className="activity-panel">
                  <h3>Recent Activity</h3>
                  <p className="activity-subtitle">Latest document state changes flowing through the queues.</p>
                  <div className="activity-list">
                    {recentActivity.length === 0 ? (
                      <div className="activity-item muted">Waiting for packet processing updates.</div>
                    ) : (
                      recentActivity.map((item) => (
                        <div key={item.jobId} className="activity-item">
                          <div>
                            <strong>{item.documentType || 'UNKNOWN'}</strong>
                            <p>{item.fileName}</p>
                          </div>
                          <span className="status-chip status-pending">{item.status}</span>
                        </div>
                      ))
                    )}
                  </div>
                </aside>
              </section>
            </>
          ) : (
            <ReviewPage
              items={reviewResults}
              onRefresh={refreshReviewQueue}
              onApprove={approveReview}
              onReject={rejectReview}
              approving={approving}
              actionErrors={actionErrors}
              apiBase={apiBase}
            />
          )}
        </main>
      </div>
    </div>
  );
}

function App() {
  return (
    <ErrorBoundary>
      <DashboardApp />
    </ErrorBoundary>
  );
}

export default App;
