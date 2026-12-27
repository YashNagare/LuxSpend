package com.luxspend.backend.search;

import java.util.UUID;

import com.luxspend.backend.search.dto.SearchResult;
import com.luxspend.backend.transaction.dto.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SearchService {

    private final SearchRepository searchRepository;

    public SearchService(SearchRepository searchRepository) {
        this.searchRepository = searchRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<SearchResult> search(UUID userId, String query, Pageable pageable) {
        if (query == null || query.trim().length() < 2 || query.trim().length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search query must contain 2-100 characters.");
        }
        if (pageable.getPageNumber() < 0 || pageable.getPageSize() < 1 || pageable.getPageSize() > 100
                || pageable.getSort().isSorted()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page size must be 1-100; sorting is fixed.");
        }
        String escapedQuery = query.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        String pattern = "%" + escapedQuery + "%";
        long total = searchRepository.count(userId, pattern);
        long requestedOffset = (long) pageable.getPageNumber() * pageable.getPageSize();
        int offset = (int) Math.min(requestedOffset, Integer.MAX_VALUE);
        var items = searchRepository.search(userId, pattern, pageable.getPageSize(), offset);
        int totalPages = (int) Math.ceil((double) total / pageable.getPageSize());
        return new PageResponse<>(items, pageable.getPageNumber(), pageable.getPageSize(), total, totalPages);
    }
}
