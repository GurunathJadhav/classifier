package com.classifier.service;

import com.classifier.dto.PolicyData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@ConditionalOnProperty(name = "app.mysql.enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class MysqlLookupService implements PolicyLookupService {

    @Qualifier("mysqlJdbcTemplate")
    private final JdbcTemplate mysqlJdbcTemplate;

    public PolicyData lookupByCoverageId(String coverageId) {
        if (coverageId == null || coverageId.isBlank()) {
            return null;
        }
        String normalized = coverageId.trim().toUpperCase();

        try {
            Map<String, Object> row = mysqlJdbcTemplate.queryForMap(
                "SELECT coverage_id, policy_holder, policy_status, plan_name FROM policies WHERE coverage_id = ?",
                normalized
            );

            return new PolicyData(
                String.valueOf(row.get("coverage_id")),
                String.valueOf(row.get("policy_holder")),
                String.valueOf(row.get("policy_status")),
                String.valueOf(row.get("plan_name"))
            );
        } catch (EmptyResultDataAccessException e) {
            log.info("MySQL lookup: no policy found for coverageId {}", coverageId);
            return null;
        } catch (DataAccessException e) {
            log.warn("MySQL lookup failed for coverageId {}", coverageId, e);
            return null;
        }
    }
}
