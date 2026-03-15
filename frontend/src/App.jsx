import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useWebSocket } from './hooks/useWebSocket';
import LiveResultFeed from './components/LiveResultFeed';
import BatchProgressBar from './components/BatchProgressBar';
import ReviewPage from './components/ReviewPage';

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
                The dashboard failed to render. Check the console for details.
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
  const [connected, setConnected] = useState(false);
  const [query, setQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [activeTab, setActiveTab] = useState('dashboard');
  const [approving, setApproving] = useState({});
  const [actionErrors, setActionErrors] = useState({});

  const refreshResults = useCallback(() => {
    fetch(`${apiBase}/results?limit=50`)
      .then((res) => res.json())
      .then((data) => {
        if (Array.isArray(data)) setResults(data);
      })
      .catch(() => setResults([]));
  }, []);

  const refreshReviewQueue = useCallback(() => {
    fetch(`${apiBase}/review-queue?limit=50`)
      .then((res) => res.json())
      .then((data) => {
        if (Array.isArray(data)) setReviewResults(data);
      })
      .catch(() => setReviewResults([]));
  }, []);

  const approveReview = useCallback(async (jobId, documentType, reviewedBy) => {
    if (!jobId) return;
    setApproving((prev) => ({ ...prev, [jobId]: true }));
    try {
      const response = await fetch(`${apiBase}/review-queue/${jobId}/approve`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json'
        },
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
  }, []);

  const rejectReview = useCallback(async (jobId, reason, reviewedBy) => {
    if (!jobId) return;
    setApproving((prev) => ({ ...prev, [jobId]: true }));
    try {
      const response = await fetch(`${apiBase}/review-queue/${jobId}/reject`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json'
        },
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
  }, []);

  const handleMessage = useCallback((payload) => {
    if (!payload) return;
    setResults((prev) => {
      const next = [payload, ...prev.filter((item) => item.jobId !== payload.jobId)];
      return next.slice(0, 200);
    });
  }, []);

  useWebSocket((payload) => {
    setConnected(true);
    handleMessage(payload);
  });

  useEffect(() => {
    refreshResults();
    refreshReviewQueue();
  }, [refreshResults, refreshReviewQueue]);

  const stats = useMemo(() => {
    const total = results.length;
    const completedResults = results.filter((r) => r.status === 'COMPLETED');
    const completed = completedResults.length;
    const review = results.filter((r) => r.status === 'REVIEW_REQUIRED').length;
    const failed = results.filter((r) => r.status === 'FAILED' || r.status === 'REJECTED').length;
    const avgConfidence = completed
      ? completedResults.reduce((sum, r) => sum + (r.confidence || 0), 0) / completed
      : 0;
    const reviewRate = total ? (review / total) * 100 : 0;
    return { total, completed, review, failed, avgConfidence, reviewRate };
  }, [results]);

  const navSelection = useMemo(() => {
    if (activeTab === 'review') return 'review';
    if (statusFilter === 'COMPLETED') return 'completed';
    if (statusFilter === 'REVIEW_REQUIRED') return 'needs_review';
    if (statusFilter === 'FAILED') return 'failed';
    if (statusFilter === 'REJECTED') return 'rejected';
    return 'overview';
  }, [activeTab, statusFilter]);

  const filteredResults = useMemo(() => {
    return results.filter((result) => {
      const matchesQuery = query
        ? `${result.fileName || ''} ${result.documentType || ''}`
            .toLowerCase()
            .includes(query.toLowerCase())
        : true;
      let matchesStatus = true;
      if (statusFilter !== 'ALL') {
        if (statusFilter === 'FAILED') {
          matchesStatus = result.status === 'FAILED' || result.status === 'REJECTED';
        } else {
          matchesStatus = result.status === statusFilter;
        }
      }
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
            <h2>Ops Console</h2>
          </div>
          <nav className="sidebar-nav">
            <button
              className={`sidebar-link ${navSelection === 'overview' ? 'sidebar-active' : ''}`}
              type="button"
              onClick={() => {
                setActiveTab('dashboard');
                setStatusFilter('ALL');
              }}
            >
              <span>Overview</span>
              <small>All live results</small>
            </button>
            <button
              className={`sidebar-link ${navSelection === 'review' ? 'sidebar-active' : ''}`}
              type="button"
              onClick={() => setActiveTab('review')}
            >
              <span>Review Queue</span>
              <small>Manual verification</small>
            </button>
            <button
              className={`sidebar-link ${navSelection === 'completed' ? 'sidebar-active' : ''}`}
              type="button"
              onClick={() => {
                setActiveTab('dashboard');
                setStatusFilter('COMPLETED');
              }}
            >
              <span>Completed</span>
              <small>Extraction done</small>
            </button>
            <button
              className={`sidebar-link ${navSelection === 'needs_review' ? 'sidebar-active' : ''}`}
              type="button"
              onClick={() => {
                setActiveTab('dashboard');
                setStatusFilter('REVIEW_REQUIRED');
              }}
            >
              <span>Needs Review</span>
              <small>Queued for approval</small>
            </button>
            <button
              className={`sidebar-link ${navSelection === 'failed' ? 'sidebar-active' : ''}`}
              type="button"
              onClick={() => {
                setActiveTab('dashboard');
                setStatusFilter('FAILED');
              }}
            >
              <span>Failed</span>
              <small>Processing errors</small>
            </button>
            <button
              className={`sidebar-link ${navSelection === 'rejected' ? 'sidebar-active' : ''}`}
              type="button"
              onClick={() => {
                setActiveTab('dashboard');
                setStatusFilter('REJECTED');
              }}
            >
              <span>Rejected</span>
              <small>Stopped by reviewer</small>
            </button>
          </nav>
          <div className="sidebar-card">
            <p>Pipeline Health</p>
            <h3>{connected ? 'Streaming' : 'Idle'}</h3>
            <span>{stats.review} pending review</span>
          </div>
          <div className="sidebar-card accent">
            <p>Avg Confidence</p>
            <h3>{stats.completed ? `${(stats.avgConfidence * 100).toFixed(1)}%` : '—'}</h3>
            <span>Verified only</span>
          </div>
        </aside>

        <main className="main-panel">
          <header className="hero">
            <div>
              <p className="hero-kicker">Document Classifier Console</p>
              <h1>Claims Intake Pipeline</h1>
              <p className="hero-subtitle">
                Track ingestion, classification, extraction, and review outcomes in real time.
              </p>
            </div>
            <div className={`status-pill ${connected ? 'status-online' : 'status-offline'}`}>
              {connected ? 'Live stream active' : 'Waiting for stream'}
            </div>
          </header>

          <section className="pipeline-bar">
            <div className="pipeline-segment">
              <p>Ingested</p>
              <strong>{stats.total}</strong>
              <span>S3 → SNS</span>
            </div>
            <div className="pipeline-segment">
              <p>Auto-classified</p>
              <strong>{stats.completed}</strong>
              <span>Extraction complete</span>
            </div>
            <div className="pipeline-segment">
              <p>Review Queue</p>
              <strong>{stats.review}</strong>
              <span>Manual verification</span>
            </div>
            <div className="pipeline-segment">
              <p>Exceptions</p>
              <strong>{stats.failed}</strong>
              <span>Failed or rejected</span>
            </div>
          </section>

          {activeTab === 'dashboard' ? (
            <>
              <section className="controls">
                <div className="search-block">
                  <label htmlFor="search">Search</label>
                  <input
                    id="search"
                    type="text"
                    placeholder="Search by file name or document type"
                    value={query}
                    onChange={(event) => setQuery(event.target.value)}
                  />
                </div>
                <div className="filter-pill">
                  <span>Filter</span>
                  <strong>{statusFilter.replace('_', ' ')}</strong>
                </div>
                <button className="ghost-button" type="button" onClick={refreshResults}>
                  Refresh
                </button>
              </section>

              <section className="status-strip">
                <div>
                  <p>Total</p>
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
                  <p>Failed</p>
                  <strong>{stats.failed}</strong>
                </div>
              </section>

              <section className="results-layout">
                <div>
                  <LiveResultFeed results={filteredResults} />
                </div>

                <aside className="activity-panel">
                  <h3>Recent Activity</h3>
                  <p className="activity-subtitle">Latest updates across the pipeline</p>
                  <div className="activity-list">
                    {recentActivity.length === 0 ? (
                      <div className="activity-item muted">Waiting for new documents.</div>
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
