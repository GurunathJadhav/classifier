package com.classifier.service;

import com.classifier.dto.ExtractedFields;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class FieldParserService {

    private static final Pattern COVERAGE_ID_LABELED = Pattern.compile(
        "(?:coverage id|coverage|coverage #|coverage no|coverage number)\\s*[:#]?\\s*((?:COV-\\d{3,})|(?:\\d{6,}))",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern COVERAGE_ID_COV = Pattern.compile("\\bCOV-\\d{3,}\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern COVERAGE_ID_NUM = Pattern.compile("\\b\\d{6,}\\b");
    private static final Pattern POLICY_NO = Pattern.compile("(?:policy no|policy number|policy)\\s*[:#]?\\s*([A-Z0-9-]{4,})", Pattern.CASE_INSENSITIVE);
    private static final Pattern CLAIM_NO = Pattern.compile("(?:claim no|claim number|claim)\\s*[:#]?\\s*([A-Z0-9-]{4,})", Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE_OF_SERVICE = Pattern.compile("(?:date of service|dos|service date)\\s*[:#]?\\s*([A-Z0-9/\\-]{6,})", Pattern.CASE_INSENSITIVE);
    
    // Fallback patterns for unlabeled fields
    private static final Pattern FALLBACK_COVERAGE_ID = Pattern.compile("\\b(\\d{9})\\b");
    private static final Pattern FALLBACK_SPOKEN_KEY = Pattern.compile("\\b(?=.*[a-zA-Z])(?=.*\\d)[a-zA-Z0-9]{5,10}\\b");

    public ExtractedFields parse(String text) {
        return parse(text, Collections.emptyMap());
    }

    public ExtractedFields parse(String text, Map<String, String> queries) {
        String spokenKey = validateSpokenKey(queries.get("SPOKEN_KEY"));
        if (spokenKey == null) {
            spokenKey = findFirst(FALLBACK_SPOKEN_KEY, text); // Unlabeled fallback
            if (spokenKey != null) spokenKey = spokenKey.toUpperCase();
        }

        String coverageId = validateCoverageId(queries.get("COVERAGE_ID"));
        
        if (coverageId == null) {
            coverageId = normalizeCoverageId(findFirst(COVERAGE_ID_LABELED, text));
        }
        if (coverageId == null) {
            coverageId = normalizeCoverageId(findFirst(COVERAGE_ID_COV, text));
        }
        if (coverageId == null) {
            coverageId = normalizeCoverageId(findFirst(FALLBACK_COVERAGE_ID, text)); // Strict 9-digit fallback
        }
        if (coverageId == null) {
            coverageId = normalizeCoverageId(findFirst(COVERAGE_ID_NUM, text));
        }
        String policyNo = validateStandardField(queries.get("POLICY_NO"));
        if (policyNo == null) {
            policyNo = findFirst(POLICY_NO, text);
        }

        String claimNo = validateStandardField(queries.get("CLAIM_NO"));
        if (claimNo == null) {
            claimNo = findFirst(CLAIM_NO, text);
        }

        String dateOfService = validateStandardField(queries.get("DATE_OF_SERVICE"));
        if (dateOfService == null) {
            dateOfService = findFirst(DATE_OF_SERVICE, text);
        }

        return new ExtractedFields(coverageId, spokenKey, policyNo, claimNo, dateOfService);
    }

    private String validateSpokenKey(String value) {
        if (value == null || value.trim().isBlank()) return null;
        value = value.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        
        // A valid spoken key typically contains both letters and numbers, length 5-10
        if (value.length() >= 5 && value.length() <= 10 && value.matches(".*[A-Z].*") && value.matches(".*\\d.*")) {
            return value;
        }
        return null;
    }

    private String validateCoverageId(String value) {
        if (value == null || value.trim().isBlank()) return null;
        value = value.trim().toUpperCase().replaceAll("[^A-Z0-9-]", "");
        if (value.matches(".*\\d{6,}.*")) {
             return value;
        }
        return null;
    }

    private String validateStandardField(String value) {
        if (value == null || value.trim().isBlank()) return null;
        String trimmed = value.trim();
        // If Textract hallucinates a long sentence or no value found, ignore it
        if (trimmed.length() > 50 || "not found".equalsIgnoreCase(trimmed) || "none".equalsIgnoreCase(trimmed)) {
            return null;
        }
        return trimmed;
    }

    private String findFirst(Pattern pattern, String text) {
        if (text == null) {
            return null;
        }
        Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            int groups = matcher.groupCount();
            String value = groups >= 1 ? matcher.group(1) : matcher.group(0);
            return value == null ? null : value.trim();
        }
        return null;
    }

    private String normalizeCoverageId(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().toUpperCase();
    }
}
