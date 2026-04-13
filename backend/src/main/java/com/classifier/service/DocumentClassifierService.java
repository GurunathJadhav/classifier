package com.classifier.service;

import com.classifier.dto.ClassificationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DocumentClassifierService {

    private static final Map<String, List<String>> RULES = buildRules();

    /**
     * STRONG SIGNALS — any ONE match here immediately classifies the document at 0.97 confidence.
     * Order matters: checked top-to-bottom, first match wins.
     * Keep these SPECIFIC and unambiguous — no generic words.
     */
    private static final Map<String, List<String>> STRONG_SIGNALS;

    static {
        STRONG_SIGNALS = new LinkedHashMap<>();

        // ── Insurance / Benefits (checked BEFORE ID_PROOF so enrollment forms win) ──
        STRONG_SIGNALS.put("INSURANCE_POLICY", List.of(
            // Enrollment forms
            "employee benefit enrollment",
            "benefit enrollment form",
            "open enrollment",
            "enrollment form",
            "benefit election form",
            "benefits enrollment",
            // Policy documents
            "policy declarations",
            "declarations page",
            "coverage schedule",
            "policy schedule",
            "certificate of insurance",
            "renewal notice",
            "summary of benefits",
            "summary plan description",
            "explanation of benefits",
            "eob",
            // Specific plan names / types
            "group term life",
            "gtl salary",
            "dental plan",
            "vision plan",
            "medical plan",
            "health plan",
            "dmba",
            "deseret",
            "choosing your benefits",
            "participant information",
            "participant authorization"
        ));

        STRONG_SIGNALS.put("CLAIMS_DOCUMENT", List.of(
            "first notice of loss",
            "claim form",
            "adjuster report",
            "proof of loss",
            "loss notification",
            "claims department",
            "insurance claim",
            "accident claim",
            "claim settlement letter"
        ));

        STRONG_SIGNALS.put("MEDICAL_REPORT", List.of(
            "medical report",
            "clinical summary",
            "discharge summary",
            "operative report",
            "pathology report",
            "radiology report",
            "attending physician statement",
            "physician certification",
            "diagnostic report"
        ));

        STRONG_SIGNALS.put("INVOICE", List.of(
            "invoice number",
            "amount due",
            "remit to",
            "bill of sale",
            "tax invoice",
            "remittance advice",
            "accounts payable",
            "purchase order number",
            "payment is due"
        ));

        // ── ID_PROOF — ONLY match on authoritative government document terms ──
        STRONG_SIGNALS.put("ID_PROOF", List.of(
            "passport number",
            "passport no",
            "driver license number",
            "driving licence number",
            "identity card number",
            "national identity number",
            "aadhaar number",
            "voter id number",
            "pan number",
            "permanent account number",
            "issuing authority",
            "place of issue",
            "machine readable zone",
            "mrz line",
            "social security number"
        ));
    }

    private final BedrockClassifierService bedrockService;

    @Value("${app.classification.threshold:0.75}")
    private double threshold;

    public ClassificationResult classify(String text) {
        if (text == null || text.isBlank()) {
            return new ClassificationResult("UNKNOWN", 0.0, List.of());
        }

        String lowerText = text.toLowerCase();

        // 1. Strong signals → immediate high-confidence match (order: insurance before ID)
        ClassificationResult strongResult = findStrongSignal(lowerText);
        if (strongResult != null) {
            return strongResult;
        }

        // 2. Keyword scoring — find best match across all types
        String bestType = "UNKNOWN";
        double bestScore = 0.0;
        List<String> bestKeywords = List.of();

        for (Map.Entry<String, List<String>> entry : RULES.entrySet()) {
            List<String> matched = entry.getValue().stream()
                .filter(lowerText::contains)
                .distinct()
                .toList();

            if (matched.isEmpty()) {
                continue;
            }

            double ratio = (double) matched.size() / entry.getValue().size();
            double score = Math.min(0.99,
                0.78
                + (ratio * 0.30)
                + (matched.size() >= 3 ? 0.05 : 0.0)
                + (matched.size() >= 6 ? 0.03 : 0.0)
            );
            if (score > bestScore) {
                bestType = entry.getKey();
                bestScore = score;
                bestKeywords = matched;
            }
        }

        // 3. If above threshold → done
        if (!"UNKNOWN".equals(bestType) && bestScore >= threshold) {
            return new ClassificationResult(bestType, bestScore, bestKeywords);
        }

        // 4. Bedrock fallback (skipped if disabled)
        ClassificationResult bedrockResult = bedrockService.classify(text);
        if (!"UNKNOWN".equalsIgnoreCase(bedrockResult.documentType())) {
            double combinedScore = Math.max(
                bedrockResult.confidence(),
                bestScore > 0 ? bestScore : threshold
            );
            return new ClassificationResult(
                bedrockResult.documentType(),
                Math.min(0.99, combinedScore),
                bedrockResult.matchedKeywords().isEmpty() ? bestKeywords : bedrockResult.matchedKeywords()
            );
        }

        // 5. Return best keyword match even below threshold rather than UNKNOWN
        if (!"UNKNOWN".equals(bestType)) {
            return new ClassificationResult(bestType, bestScore, bestKeywords);
        }

        return new ClassificationResult("UNKNOWN", bestScore, bestKeywords);
    }

    private ClassificationResult findStrongSignal(String lowerText) {
        for (Map.Entry<String, List<String>> entry : STRONG_SIGNALS.entrySet()) {
            for (String signal : entry.getValue()) {
                if (lowerText.contains(signal)) {
                    return new ClassificationResult(entry.getKey(), 0.97, List.of(signal));
                }
            }
        }
        return null;
    }

    private static Map<String, List<String>> buildRules() {
        Map<String, List<String>> rules = new LinkedHashMap<>();

        // ── INSURANCE_POLICY — includes benefit enrollment, health plans ──────
        rules.put("INSURANCE_POLICY", List.of(
            // Core policy terms
            "policy", "policy number", "policy no", "policy holder", "policyholder",
            "insured", "insurer", "insurance", "underwriter",
            // Coverage
            "coverage", "coverage id", "coverage limit", "coverage amount", "coverage period",
            "sum insured", "sum assured",
            // Financial
            "premium", "deductible", "co-payment", "copay", "coinsurance",
            // Dates
            "effective date", "expiration date", "policy period", "renewal date",
            // Policy structure
            "endorsement", "declarations", "rider", "exclusion", "beneficiary",
            "liability", "plan name", "plan type", "group policy",
            // Insurance types
            "life insurance", "health insurance", "auto insurance", "home insurance",
            "general insurance", "term plan", "whole life", "annuity",
            // Benefit enrollment specific
            "enrollment", "enroll", "re-enroll", "open enrollment", "mid-year change",
            "benefit", "benefits", "employee benefit", "benefit plan", "benefit election",
            "medical plan", "dental plan", "vision plan", "health plan",
            "myself and", "dependent", "dependents", "spouse",
            "employer", "employer authorization", "employer use only",
            "participant", "participant information", "participant authorization",
            "group term life", "gtl", "dmba", "deseret",
            "choosing your benefits", "who to enroll",
            // Generic insurance plan terms
            "annual eye exam", "in-network", "out-of-network", "deductible",
            "hmo", "ppo", "epo", "hdhp", "hsa", "fsa",
            "cobra", "open enrollment period"
        ));

        // ── CLAIMS_DOCUMENT ───────────────────────────────────────────────────
        rules.put("CLAIMS_DOCUMENT", List.of(
            "claim", "claim number", "claim no", "claim id", "claim form", "claim amount",
            "claimant", "claimant name", "claim date", "claim status",
            "loss date", "date of loss", "accident", "incident", "incident date",
            "damage", "damage assessment", "cause of loss",
            "adjuster", "adjuster name", "adjuster report", "claims adjuster",
            "settlement", "settlement amount", "reimbursement", "compensation",
            "repair estimate", "repair cost",
            "health claim", "medical claim", "vehicle claim", "property claim",
            "police report", "fnol", "proof of loss"
        ));

        // ── MEDICAL_REPORT ────────────────────────────────────────────────────
        rules.put("MEDICAL_REPORT", List.of(
            "patient", "patient name", "patient id", "medical record number",
            "doctor", "physician", "physician name", "attending physician", "specialist",
            "hospital", "hospital name", "clinic", "healthcare provider",
            "provider", "provider name", "provider npi",
            "diagnosis", "primary diagnosis", "icd", "icd code",
            "treatment", "treatment plan", "procedure", "procedure code", "cpt code",
            "prescription", "medication", "dosage",
            "clinical summary", "discharge summary", "operative report",
            "lab result", "pathology", "radiology", "x-ray", "mri", "ct scan",
            "consultation", "referral",
            "symptoms", "chief complaint", "medical history",
            "vitals", "blood pressure", "heart rate",
            "date of service", "date of visit"
        ));

        // ── INVOICE ───────────────────────────────────────────────────────────
        rules.put("INVOICE", List.of(
            "invoice", "invoice number", "invoice no", "invoice date",
            "bill to", "billed to", "billing address",
            "amount due", "balance due", "total amount", "grand total", "subtotal",
            "tax", "vat", "gst", "tax amount",
            "quantity", "qty", "unit price", "line item",
            "payment terms", "payment due", "due date",
            "remittance", "remit to",
            "vendor", "supplier", "purchase order", "po number",
            "service fee", "service charge",
            "receipt", "credit note", "debit note"
        ));

        // ── ID_PROOF — ONLY authoritative ID document terms, NO generic form fields ──
        rules.put("ID_PROOF", List.of(
            // Document types
            "passport", "passport no", "passport number",
            "driver license", "driver's license", "driving license",
            "identity card", "id card", "national id",
            "aadhaar", "aadhar", "uid number",
            "voter id", "voter card", "election card",
            "pan card", "pan number", "permanent account number",
            "social security number", "ssn",
            // Authoritative fields specific to ID docs
            "issuing authority", "issued by", "issuing country",
            "place of issue", "country of issue",
            "nationality", "country of birth", "place of birth",
            "expiry date", "valid until", "valid through",
            "document number", "id number",
            "mrz", "machine readable zone",
            // Physical ID doc markers
            "fingerprint", "biometric",
            "holder's signature",
            "national identity number",
            "registration number"
            // NOTE: Removed "signature", "address", "date of birth", "photo", "photograph"
            // These appear on EVERY form and cause false positives
        ));

        return rules;
    }
}
