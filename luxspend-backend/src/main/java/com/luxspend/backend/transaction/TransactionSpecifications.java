package com.luxspend.backend.transaction;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

public final class TransactionSpecifications {

    private TransactionSpecifications() {
    }

    public static Specification<FinancialTransaction> forUser(UUID userId, TransactionFilter filter) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(criteriaBuilder.equal(root.get("user").get("id"), userId));
            predicates.add(criteriaBuilder.isNull(root.get("archivedAt")));

            if (filter.type() != null) {
                predicates.add(criteriaBuilder.equal(root.get("type"), filter.type()));
            }
            if (filter.from() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("transactionDate"), filter.from()));
            }
            if (filter.to() != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("transactionDate"), filter.to()));
            }
            if (filter.categoryId() != null) {
                predicates.add(criteriaBuilder.equal(root.get("category").get("id"), filter.categoryId()));
            }
            if (filter.accountId() != null) {
                predicates.add(criteriaBuilder.equal(root.get("account").get("id"), filter.accountId()));
            }
            if (filter.paymentMode() != null) {
                predicates.add(criteriaBuilder.equal(root.get("paymentMode"), filter.paymentMode()));
            }
            if (StringUtils.hasText(filter.query())) {
                String search = escapeLikePattern(filter.query().trim().toLowerCase(Locale.ROOT));
                String pattern = "%" + search + "%";
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("description")), pattern, '\\'),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("merchant")), pattern, '\\')
                ));
            }
            if (filter.minimumAmount() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("amount"), filter.minimumAmount()));
            }
            if (filter.maximumAmount() != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("amount"), filter.maximumAmount()));
            }
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static String escapeLikePattern(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
