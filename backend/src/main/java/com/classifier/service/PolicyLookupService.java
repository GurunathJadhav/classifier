package com.classifier.service;

import com.classifier.dto.PolicyData;

public interface PolicyLookupService {
    PolicyData lookupByCoverageId(String coverageId);
}
