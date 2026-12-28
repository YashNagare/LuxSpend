package com.luxspend.backend.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import com.luxspend.backend.transaction.dto.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class SearchServiceTest {

    @Test
    void rejectsShortSearchTermsBeforeQueryingStorage() {
        SearchService service = new SearchService(mock(SearchRepository.class));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.search(UUID.randomUUID(), " ", PageRequest.of(0, 20))
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void rejectsNullAndOverlongSearchTerms() {
        SearchService service = new SearchService(mock(SearchRepository.class));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.search(UUID.randomUUID(), null, PageRequest.of(0, 20))
                ).getStatusCode()
        );
        assertEquals(
                HttpStatus.BAD_REQUEST,
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.search(UUID.randomUUID(), "x".repeat(101), PageRequest.of(0, 20))
                ).getStatusCode()
        );
    }

    @Test
    void rejectsInvalidPagingAndClientSelectedSort() {
        SearchService service = new SearchService(mock(SearchRepository.class));
        UUID userId = UUID.randomUUID();

        Pageable zeroSize = mock(Pageable.class);
        when(zeroSize.getPageNumber()).thenReturn(0);
        when(zeroSize.getPageSize()).thenReturn(0);
        when(zeroSize.getSort()).thenReturn(Sort.unsorted());
        assertEquals(
                HttpStatus.BAD_REQUEST,
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.search(userId, "food", zeroSize)
                ).getStatusCode()
        );
        assertEquals(
                HttpStatus.BAD_REQUEST,
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.search(userId, "food", PageRequest.of(0, 20, Sort.by("name")))
                ).getStatusCode()
        );
        Pageable oversized = mock(Pageable.class);
        when(oversized.getPageNumber()).thenReturn(0);
        when(oversized.getPageSize()).thenReturn(101);
        when(oversized.getSort()).thenReturn(Sort.unsorted());
        assertEquals(
                HttpStatus.BAD_REQUEST,
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.search(userId, "food", oversized)
                ).getStatusCode()
        );
    }

    @Test
    void trimsAndEscapesSearchWildcardsAndReturnsPageMetadata() {
        SearchRepository repository = mock(SearchRepository.class);
        SearchService service = new SearchService(repository);
        UUID userId = UUID.randomUUID();
        String escapedPattern = "%a\\\\b\\%\\_%";
        when(repository.count(userId, escapedPattern)).thenReturn(41L);
        when(repository.search(userId, escapedPattern, 10, 20)).thenReturn(List.of());

        PageResponse<?> response = service.search(
                userId,
                "  a\\b%_ ",
                PageRequest.of(2, 10)
        );

        assertEquals(2, response.page());
        assertEquals(10, response.size());
        assertEquals(41, response.totalElements());
        assertEquals(5, response.totalPages());
        assertTrue(response.items().isEmpty());
        verify(repository).count(eq(userId), eq(escapedPattern));
        verify(repository).search(userId, escapedPattern, 10, 20);
    }

    @Test
    void emptySearchResultsHaveNoPages() {
        SearchRepository repository = mock(SearchRepository.class);
        SearchService service = new SearchService(repository);
        UUID userId = UUID.randomUUID();
        when(repository.count(userId, "%xx%")).thenReturn(0L);
        when(repository.search(userId, "%xx%", 20, 0)).thenReturn(List.of());

        PageResponse<?> response = service.search(userId, "xx", PageRequest.of(0, 20));

        assertEquals(0, response.totalPages());
        assertEquals(0, response.totalElements());
    }
}
