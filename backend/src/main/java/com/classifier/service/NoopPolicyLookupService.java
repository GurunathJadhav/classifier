package com.classifier.service;

import com.classifier.dto.PolicyData;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnMissingBean(PolicyLookupService.class)
public class NoopPolicyLookupService implements PolicyLookupService {
    @Override
    public PolicyData lookupByCoverageId(String coverageId) {
        return null;
    }
}
