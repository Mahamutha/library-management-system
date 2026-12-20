package com.learning.library.strategy;

import com.learning.library.entity.Book;
import com.learning.library.exception.InvalidInputException;
import java.util.Locale;

public final class TitleContains implements BookSearchStrategy {
    private final String query;

    public TitleContains(String query) {
        this.query = normalizeQuery(query);
    }

    static String normalizeQuery(String query) {
        if (query == null || query.isBlank()) {
            throw new InvalidInputException("Search text is required.");
        }
        return query.trim().toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean matches(Book book) {
        return book.title().toLowerCase(Locale.ROOT).contains(query);
    }
}
