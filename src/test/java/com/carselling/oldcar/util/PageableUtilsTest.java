package com.carselling.oldcar.util;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.*;

class PageableUtilsTest {

    @Test
    void createPageable_capsPageSizeAndHandlesBlankSort() {
        Pageable pageable = PageableUtils.createPageable(-2, 500, "   ");
        assertEquals(0, pageable.getPageNumber());
        assertEquals(100, pageable.getPageSize());
        assertEquals(Sort.Direction.DESC, pageable.getSort().getOrderFor("createdAt").getDirection());
    }

    @Test
    void createPageable_fourArgOverloadCapsSizeAndSupportsUnsorted() {
        Pageable pageable = PageableUtils.createPageable(1, 250, "", "asc");
        assertEquals(1, pageable.getPageNumber());
        assertEquals(100, pageable.getPageSize());
        assertTrue(pageable.getSort().isUnsorted());

        Pageable sorted = PageableUtils.createPageable(0, 0, "price", "asc");
        assertEquals(20, sorted.getPageSize());
        assertEquals(Sort.Direction.ASC, sorted.getSort().getOrderFor("price").getDirection());
    }
}
