package com.msoft.mbi.data.api.dtos;

import org.springframework.data.domain.Page;
import java.util.List;

/** Stable wire contract; does not expose Spring Data's internal Page implementation. */
public record PageResult<T>(List<T> content, int page, int size, long totalElements,
                            int totalPages, boolean first, boolean last) {
    public static <T> PageResult<T> from(Page<T> result) {
        return new PageResult<>(List.copyOf(result.getContent()), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast());
    }
}
