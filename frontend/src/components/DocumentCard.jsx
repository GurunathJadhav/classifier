import React from 'react';

const statusBadge = (status) => {
  if (!status) return 'status-unknown';
  const normalized = status.toLowerCase();
  if (normalized.includes('complete')) return 'status-complete';
  if (normalized.includes('review')) return 'status-review';
  if (normalized.includes('fail')) return 'status-failed';
  if (normalized.includes('reject')) return 'status-rejected';
  return 'status-pending';
};

const formatConfidence = (confidence) => {
  if (confidence === null || confidence === undefined) return '0.0%';
  return `${(confidence * 100).toFixed(1)}%`;
};

const DocumentCard = ({ result, actions, extra }) => {
  const showConfidence = result.status === 'COMPLETED';
  return (
    <article className="result-card">
      <div className="card-header">
        <div>
          <p className="file-name">{result.fileName}</p>
          <h3>{result.documentType || 'UNKNOWN'}</h3>
          <p className="job-id">Job: {result.jobId}</p>
        </div>
        <span className={`status-chip ${statusBadge(result.status)}`}>{result.status}</span>
      </div>
      <div className="confidence">
        <p>Confidence</p>
        {showConfidence ? (
          <strong>{formatConfidence(result.confidence)}</strong>
        ) : (
          <span className="confidence-muted">Pending verification</span>
        )}
      </div>
      <div className="fields">
        <div>
          <span>Coverage ID</span>
          <p>{result.fields?.coverageId || '—'}</p>
        </div>
        <div>
          <span>Policy No</span>
          <p>{result.fields?.policyNo || '—'}</p>
        </div>
        <div>
          <span>Claim No</span>
          <p>{result.fields?.claimNo || '—'}</p>
        </div>
        <div>
          <span>Date of Service</span>
          <p>{result.fields?.dateOfService || '—'}</p>
        </div>
      </div>
      <div className="policy">
        <p>Policy Holder</p>
        <strong>{result.policyData?.policyHolder || 'Not found'}</strong>
        <span>{result.policyData?.planName || '—'}</span>
      </div>
      {result.rejectionReason ? (
        <div className="rejection-reason">
          <p>Rejection Reason</p>
          <span>{result.rejectionReason}</span>
        </div>
      ) : null}
      {result.reviewedAt ? (
        <div className="review-meta">
          <p>Review Log</p>
          <span>{result.reviewedBy || 'manual'}</span>
          <span>{result.reviewedAt}</span>
        </div>
      ) : null}
      {actions ? <div className="card-actions">{actions}</div> : null}
      {extra ? <div className="card-extra">{extra}</div> : null}
    </article>
  );
};

export default DocumentCard;
