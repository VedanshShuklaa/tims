package com.college.cremas.controller;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Shared rules for list endpoints: at most 100 rows per page, search by prefix. */
final class Lists {

    private Lists() {}

    static Pageable page(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("id"));
    }

    /** "ann" becomes "ann%". LIKE wildcards typed by the user are escaped with ! (see ESCAPE '!' in the queries). */
    static String prefix(String q) {
        return q.trim().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
