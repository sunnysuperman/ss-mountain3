package com.sunnysuperman.mountain.lang.test.pagination;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.mountain.lang.pagination.PageQuery;
import com.sunnysuperman.mountain.lang.pagination.PullPageQuery;
import com.sunnysuperman.validation.api.exception.ValidationsException;

class PageQueryTest {
    @Test
    void testPage() {
        PageQuery q = new PageQuery();

        assertEquals("page", assertThrows(ValidationsException.class, q::validate).getInvalidMessage());

        q.forPage(10);
        q.validate();

        q.forPage(100);
        q.validate();

        q.forPage(101);
        assertEquals("page.limit", assertThrows(ValidationsException.class, q::validate).getInvalidMessage());
    }

    @Test
    void testPullPage() {
        PullPageQuery q = new PullPageQuery();

        assertEquals("pullPage", assertThrows(ValidationsException.class, q::validate).getInvalidMessage());

        q.forPullPage(10);
        q.validate();

        q.forPullPage(100);
        q.validate();

        q.forPullPage(101);
        assertEquals("pullPage.limit", assertThrows(ValidationsException.class, q::validate).getInvalidMessage());
    }
}
