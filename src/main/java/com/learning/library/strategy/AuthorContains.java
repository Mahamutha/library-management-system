package com.learning.library.strategy;

import com.learning.library.entity.Book;
import java.util.Locale;

public final class AuthorContains implements BookSearchStrategy {
    private final String query;

    public AuthorContains(String query) {
        this.query = TitleContains.normalizeQuery(query);
    }

    @Override
    public boolean matches(Book book) {
        return book.author().toLowerCase(Locale.ROOT).contains(query);
    }
}
