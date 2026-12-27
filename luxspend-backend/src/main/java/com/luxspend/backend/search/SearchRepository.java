package com.luxspend.backend.search;

import java.util.List;
import java.util.UUID;

import com.luxspend.backend.search.dto.SearchResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SearchRepository {

    private static final String SEARCHABLE_RECORDS = """
            SELECT 'TRANSACTION' AS resource_type, id, description AS title, merchant AS context,
                   transaction_date AS record_date
            FROM transactions
            WHERE user_id = ? AND archived_at IS NULL
            UNION ALL
            SELECT 'ACCOUNT', id, name, institution, NULL::date
            FROM accounts
            WHERE user_id = ? AND archived_at IS NULL
            UNION ALL
            SELECT 'CATEGORY', id, name, category_type, NULL::date
            FROM categories
            WHERE user_id = ? AND archived_at IS NULL
            UNION ALL
            SELECT 'INVESTMENT', id, name, asset_type, purchase_date
            FROM investments
            WHERE user_id = ? AND archived_at IS NULL
            UNION ALL
            SELECT 'GOAL', id, name, NULL::varchar, target_date
            FROM goals
            WHERE user_id = ? AND archived_at IS NULL
            UNION ALL
            SELECT 'SUBSCRIPTION', id, name, status, next_due_date
            FROM subscriptions
            WHERE user_id = ? AND archived_at IS NULL
            UNION ALL
            SELECT 'CARD', id, nickname, issuer, NULL::date
            FROM cards
            WHERE user_id = ? AND archived_at IS NULL
            """;

    private final JdbcTemplate jdbcTemplate;

    public SearchRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<SearchResult> search(UUID userId, String pattern, int limit, int offset) {
        String sql = """
                SELECT resource_type, id, title, context, record_date
                FROM (%s) records
                WHERE LOWER(title) LIKE LOWER(?) ESCAPE '\\'
                   OR LOWER(COALESCE(context, '')) LIKE LOWER(?) ESCAPE '\\'
                ORDER BY record_date DESC NULLS LAST, title ASC, id ASC
                LIMIT ? OFFSET ?
                """.formatted(SEARCHABLE_RECORDS);
        Object[] parameters = searchParameters(userId, pattern);
        Object[] queryParameters = java.util.Arrays.copyOf(parameters, parameters.length + 2);
        queryParameters[parameters.length] = limit;
        queryParameters[parameters.length + 1] = offset;
        return jdbcTemplate.query(sql, (resultSet, rowNumber) -> new SearchResult(
                resultSet.getString("resource_type"),
                resultSet.getObject("id", UUID.class),
                resultSet.getString("title"),
                resultSet.getString("context"),
                resultSet.getObject("record_date", java.time.LocalDate.class)
        ), queryParameters);
    }

    public long count(UUID userId, String pattern) {
        String sql = """
                SELECT COUNT(*)
                FROM (%s) records
                WHERE LOWER(title) LIKE LOWER(?) ESCAPE '\\'
                   OR LOWER(COALESCE(context, '')) LIKE LOWER(?) ESCAPE '\\'
                """.formatted(SEARCHABLE_RECORDS);
        Long count = jdbcTemplate.queryForObject(sql, Long.class, searchParameters(userId, pattern));
        return count == null ? 0 : count;
    }

    private static Object[] searchParameters(UUID userId, String pattern) {
        Object[] parameters = new Object[9];
        java.util.Arrays.fill(parameters, userId);
        parameters[7] = pattern;
        parameters[8] = pattern;
        return parameters;
    }
}
