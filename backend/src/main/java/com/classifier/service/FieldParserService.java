package com.classifier.service;

import com.classifier.dto.ExtractedFields;
import org.springframework.stereotype.Service;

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

    public ExtractedFields parse(String text) {
        String coverageId = normalizeCoverageId(findFirst(COVERAGE_ID_LABELED, text));
        if (coverageId == null) {
            coverageId = normalizeCoverageId(findFirst(COVERAGE_ID_COV, text));
        }
        if (coverageId == null) {
            coverageId = normalizeCoverageId(findFirst(COVERAGE_ID_NUM, text));
        }
        String policyNo = findFirst(POLICY_NO, text);
        String claimNo = findFirst(CLAIM_NO, text);
        String dateOfService = findFirst(DATE_OF_SERVICE, text);

        return new ExtractedFields(coverageId, policyNo, claimNo, dateOfService);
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
