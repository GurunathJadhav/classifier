import React, { useState } from 'react';

const statusBadge = (status) => {
  if (!status) return 'status-unknown';
  const s = status.toLowerCase();
  if (s.includes('complete')) return 'status-complete';
  if (s.includes('review')) return 'status-review';
  if (s.includes('exception')) return 'status-failed';
  if (s.includes('fail')) return 'status-failed';
  if (s.includes('reject')) return 'status-rejected';
  return 'status-pending';
};

const formatConfidence = (confidence) => {
  if (confidence === null || confidence === undefined) return '—';
  const normalized = confidence > 1 ? confidence / 100 : confidence;
  return `${(normalized * 100).toFixed(1)}%`;
};

const keywords = (value) => {
  if (!value) return [];
  return value.split(',').map((item) => item.trim()).filter(Boolean);
};

// Render extracted text as clean sections, split by line breaks / known patterns
const FormattedText = ({ text }) => {
  if (!text) return <p className="raw-text-empty">No extracted text available.</p>;

  // Split into lines, group non-empty into blocks
  const lines = text.split(/\r?\n/).map((l) => l.trim());
  const blocks = [];
  let current = [];

  for (const line of lines) {
    if (line === '') {
      if (current.length > 0) {
        blocks.push(current.join('\n'));
        current = [];
      }
    } else {
      current.push(line);
    }
  }
  if (current.length > 0) blocks.push(current.join('\n'));

  if (blocks.length === 0) return <p className="raw-text-empty">No content found.</p>;

  return (
    <div className="extracted-text-blocks">
      {blocks.slice(0, 30).map((block, i) => (
        <div key={i} className="extracted-block">
          {block}
        </div>
      ))}
      {blocks.length > 30 && (
        <p className="extracted-more">+ {blocks.length - 30} more sections…</p>
      )}
    </div>
  );
};

const FieldRow = ({ label, value }) => (
  <div className="field-row">
    <span className="field-label">{label}</span>
    <span className="field-value">{value || '—'}</span>
  </div>
);

const DocumentCard = ({ result, actions, extra }) => {
  const [showText, setShowText] = useState(false);
  const matchedKeywords = keywords(result.matchedKeywords);

  return (
    <article className="result-card">
      {/* Header */}
      <div className="card-header">
        <div>
          <p className="file-name">{result.fileName}</p>
          <h3>{result.documentType || 'UNKNOWN'}</h3>
          <p className="job-id">Job: {result.jobId}</p>
        </div>
        <span className={`status-chip ${statusBadge(result.status)}`}>{result.status}</span>
      </div>

      {/* Meta pills */}
      <div className="meta-row">
        <span className="meta-pill">Packet: {result.packetName || result.packetId || '—'}</span>
        <span className="meta-pill">Queue: {result.queueName || 'pending'}</span>
        <span className="meta-pill">Pages: {result.totalPages || 0}</span>
      </div>

      {/* Confidence grid */}
      <div className="confidence-grid">
        <div className="confidence">
          <p>Classification</p>
          <strong>{formatConfidence(result.confidence)}</strong>
        </div>
        <div className="confidence">
          <p>Textract OCR</p>
          <strong>{formatConfidence(result.textractConfidence)}</strong>
        </div>
        <div className="confidence">
          <p>Routing Score</p>
          <strong>{formatConfidence(result.routingScore)}</strong>
        </div>
      </div>

      {/* Extracted fields — dynamic based on doc type */}
      <div className="fields-section">
        <p className="fields-title">Extracted Fields</p>
        <div className="fields-grid">
          {result.fields?.policyNo     && <FieldRow label="Policy No"        value={result.fields.policyNo} />}
          {result.fields?.spokenKey    && <FieldRow label="Spoken Key"       value={result.fields.spokenKey} />}
          {result.fields?.coverageId   && <FieldRow label="Coverage ID"       value={result.fields.coverageId} />}
          {result.fields?.claimNo      && <FieldRow label="Claim No"          value={result.fields.claimNo} />}
          {result.fields?.dateOfService && <FieldRow label="Date of Service"  value={result.fields.dateOfService} />}
          {result.fields?.invoiceNumber && <FieldRow label="Invoice Number"   value={result.fields.invoiceNumber} />}
          {result.fields?.totalAmount  && <FieldRow label="Total Amount"      value={result.fields.totalAmount} />}
          {result.fields?.vendor       && <FieldRow label="Vendor"            value={result.fields.vendor} />}
          {result.fields?.patientName  && <FieldRow label="Patient"           value={result.fields.patientName} />}
          {result.fields?.diagnosis    && <FieldRow label="Diagnosis"         value={result.fields.diagnosis} />}
          {result.policyData?.policyHolder && <FieldRow label="Policy Holder" value={result.policyData.policyHolder} />}
          {result.policyData?.planName    && <FieldRow label="Plan"           value={result.policyData.planName} />}
          {!result.fields && !result.policyData?.policyHolder && (
            <span className="field-empty">No structured fields extracted</span>
          )}
        </div>
      </div>

      {/* Matched keywords */}
      {matchedKeywords.length > 0 && (
        <div className="keyword-block">
          <p>Matched Keywords</p>
          <div className="keyword-list">
            {matchedKeywords.map((kw) => (
              <span key={kw} className="meta-pill keyword">{kw}</span>
            ))}
          </div>
        </div>
      )}

      {/* Extracted text — collapsible, formatted */}
      <div className="raw-text-section">
        <button
          type="button"
          className="raw-text-toggle"
          onClick={() => setShowText((v) => !v)}
        >
          {showText ? '▾ Hide Extracted Text' : '▸ Show Extracted Text'}
          {result.rawText && (
            <span className="raw-text-length">
              {' '}({result.rawText.length.toLocaleString()} chars)
            </span>
          )}
        </button>
        {showText && <FormattedText text={result.rawText} />}
      </div>

      {/* Rejection reason */}
      {result.rejectionReason && (
        <div className="rejection-reason">
          <p>Reason</p>
          <span>{result.rejectionReason}</span>
        </div>
      )}

      {/* Review log */}
      {result.reviewedAt && (
        <div className="review-meta">
          <p>Review Log</p>
          <span>{result.reviewedBy || 'manual'}</span>
          <span>{result.reviewedAt}</span>
        </div>
      )}

      {actions ? <div className="card-actions">{actions}</div> : null}
      {extra ? <div className="card-extra">{extra}</div> : null}
    </article>
  );
};

export default DocumentCard;
