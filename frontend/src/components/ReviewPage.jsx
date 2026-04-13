import React, { useEffect, useMemo, useRef, useState } from 'react';
import DocumentCard from './DocumentCard';

const docTypeOptions = [
  'INSURANCE_POLICY',
  'CLAIMS_DOCUMENT',
  'MEDICAL_REPORT',
  'INVOICE',
  'ID_PROOF',
  'UNKNOWN'
];

const ReviewPage = ({ items, onRefresh, onApprove, onReject, approving, actionErrors, apiBase }) => {
  const [typeEdits, setTypeEdits] = useState({});
  const [typeErrors, setTypeErrors] = useState({});
  const [rejectReasons, setRejectReasons] = useState({});
  const [rejectErrors, setRejectErrors] = useState({});
  const [reviewers, setReviewers] = useState({});
  const [reviewerErrors, setReviewerErrors] = useState({});
  const [previewOpenId, setPreviewOpenId] = useState(null);
  const [previewState, setPreviewState] = useState({});
  const [previewLoading, setPreviewLoading] = useState({});
  const [previewError, setPreviewError] = useState({});
  const previewUrlsRef = useRef({});

  useEffect(() => {
    return () => {
      Object.values(previewUrlsRef.current).forEach((url) => {
        if (url) URL.revokeObjectURL(url);
      });
    };
  }, []);

  const defaultTypeFor = useMemo(() => {
    const defaults = {};
    items.forEach((item) => {
      if (item.documentType && item.documentType !== 'UNKNOWN') {
        defaults[item.jobId] = item.documentType;
      }
    });
    return defaults;
  }, [items]);

  const getTypeValue = (result) => {
    if (typeEdits[result.jobId] !== undefined) return typeEdits[result.jobId];
    return defaultTypeFor[result.jobId] || '';
  };

  const getReviewerValue = (result) => reviewers[result.jobId] || '';

  const handleTypeChange = (jobId, value) => {
    setTypeEdits((prev) => ({ ...prev, [jobId]: value }));
    setTypeErrors((prev) => ({ ...prev, [jobId]: null }));
  };

  const handleRejectReasonChange = (jobId, value) => {
    setRejectReasons((prev) => ({ ...prev, [jobId]: value }));
    setRejectErrors((prev) => ({ ...prev, [jobId]: null }));
  };

  const handleReviewerChange = (jobId, value) => {
    setReviewers((prev) => ({ ...prev, [jobId]: value }));
    setReviewerErrors((prev) => ({ ...prev, [jobId]: null }));
  };

  const handleApprove = (jobId, documentType, reviewer) => {
    if (!documentType || !documentType.trim()) {
      setTypeErrors((prev) => ({ ...prev, [jobId]: 'Document type is required.' }));
      return;
    }
    onApprove?.(jobId, documentType.trim().toUpperCase(), reviewer?.trim() || 'manual');
  };

  const handleReject = (jobId, reviewer) => {
    const reason = rejectReasons[jobId];
    if (!reason || !reason.trim()) {
      setRejectErrors((prev) => ({ ...prev, [jobId]: 'Rejection reason is required.' }));
      return;
    }
    const ok = window.confirm('Reject this document? This will stop extraction for it.');
    if (!ok) return;
    onReject?.(jobId, reason.trim(), reviewer?.trim() || 'manual');
  };

  const togglePreview = async (jobId) => {
    if (!apiBase) return;
    if (previewOpenId === jobId) {
      setPreviewOpenId(null);
      return;
    }
    setPreviewOpenId(jobId);
    if (previewState[jobId]) return;

    setPreviewLoading((prev) => ({ ...prev, [jobId]: true }));
    setPreviewError((prev) => ({ ...prev, [jobId]: null }));
    try {
      const response = await fetch(`${apiBase}/documents/${jobId}/content`);
      if (!response.ok) {
        const message = await response.text();
        throw new Error(message || `Preview failed (${response.status})`);
      }
      const blob = await response.blob();
      const url = URL.createObjectURL(blob);
      if (previewUrlsRef.current[jobId]) {
        URL.revokeObjectURL(previewUrlsRef.current[jobId]);
      }
      previewUrlsRef.current[jobId] = url;
      setPreviewState((prev) => ({ ...prev, [jobId]: { url, type: blob.type } }));
    } catch (error) {
      console.error('Preview failed', error);
      setPreviewError((prev) => ({ ...prev, [jobId]: error.message || 'Unable to load preview.' }));
    } finally {
      setPreviewLoading((prev) => {
        const next = { ...prev };
        delete next[jobId];
        return next;
      });
    }
  };

  const renderPreview = (jobId) => {
    if (previewOpenId !== jobId) return null;
    if (previewLoading[jobId]) {
      return <div className="preview-loading">Loading preview...</div>;
    }
    if (previewError[jobId]) {
      return <div className="preview-error">{previewError[jobId]}</div>;
    }
    const preview = previewState[jobId];
    if (!preview) return null;
    if (preview.type === 'application/pdf') {
      return (
        <iframe
          className="document-preview"
          src={preview.url}
          title="Document preview"
        />
      );
    }
    if (preview.type && preview.type.startsWith('image/')) {
      return <img className="document-preview image" src={preview.url} alt="Document preview" />;
    }
    return (
      <div className="preview-fallback">
        <p>Preview not available for this file type.</p>
        <a href={preview.url} target="_blank" rel="noreferrer">
          Open file
        </a>
      </div>
    );
  };

  return (
    <section className="review-page">
      <div className="review-header">
        <div>
          <h2>Review Queue</h2>
          <p>Documents routed into the human queue because confidence landed between the configured thresholds.</p>
        </div>
        <button className="ghost-button" type="button" onClick={onRefresh}>
          Refresh Review Queue
        </button>
      </div>

      {items.length === 0 ? (
        <div className="empty-state">
          <h3>No items in review</h3>
          <p>All documents are classified or completed.</p>
        </div>
      ) : (
        <section className="results-grid">
          {items.map((result) => {
            const isApproving = Boolean(approving?.[result.jobId]);
            const typeValue = getTypeValue(result);
            const rejectReasonValue = rejectReasons[result.jobId] || '';
            const reviewerValue = getReviewerValue(result);
            const actionError = actionErrors?.[result.jobId];
            return (
              <DocumentCard
                key={result.jobId}
                result={result}
                actions={
                  <div className="review-actions">
                    <div className="review-input">
                      <label htmlFor={`reviewer-${result.jobId}`}>Reviewer</label>
                      <input
                        id={`reviewer-${result.jobId}`}
                        value={reviewerValue}
                        placeholder="Name or initials"
                        onChange={(event) => handleReviewerChange(result.jobId, event.target.value)}
                      />
                      {reviewerErrors[result.jobId] ? (
                        <span className="input-error">{reviewerErrors[result.jobId]}</span>
                      ) : null}
                    </div>
                    <div className="review-input">
                      <label htmlFor={`doctype-${result.jobId}`}>Document Type</label>
                      <input
                        id={`doctype-${result.jobId}`}
                        list="doc-type-options"
                        value={typeValue}
                        placeholder="Select or type document type"
                        onChange={(event) => handleTypeChange(result.jobId, event.target.value)}
                      />
                      {typeErrors[result.jobId] ? (
                        <span className="input-error">{typeErrors[result.jobId]}</span>
                      ) : null}
                    </div>
                    <div className="review-input">
                      <label htmlFor={`reject-${result.jobId}`}>Rejection Reason</label>
                      <textarea
                        id={`reject-${result.jobId}`}
                        rows={3}
                        value={rejectReasonValue}
                        placeholder="Required only if rejecting"
                        onChange={(event) => handleRejectReasonChange(result.jobId, event.target.value)}
                      />
                      {rejectErrors[result.jobId] ? (
                        <span className="input-error">{rejectErrors[result.jobId]}</span>
                      ) : null}
                    </div>
                    <div className="review-buttons">
                      <button
                        className="secondary-button"
                        type="button"
                        onClick={() => togglePreview(result.jobId)}
                      >
                        {previewOpenId === result.jobId ? 'Hide Document' : 'View Document'}
                      </button>
                      <button
                        className="secondary-button danger"
                        type="button"
                        onClick={() => handleReject(result.jobId, reviewerValue)}
                        disabled={isApproving}
                      >
                        Reject
                      </button>
                      <button
                        className="primary-button"
                        type="button"
                        onClick={() => handleApprove(result.jobId, typeValue, reviewerValue)}
                        disabled={isApproving}
                      >
                        {isApproving ? 'Approving...' : 'Approve & Start Extraction'}
                      </button>
                    </div>
                    {actionError ? <div className="action-error">{actionError}</div> : null}
                  </div>
                }
                extra={renderPreview(result.jobId)}
              />
            );
          })}
        </section>
      )}
      <datalist id="doc-type-options">
        {docTypeOptions.map((option) => (
          <option key={option} value={option} />
        ))}
      </datalist>
    </section>
  );
};

export default ReviewPage;
