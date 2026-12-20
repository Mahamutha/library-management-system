package com.learning.library.strategy;

import com.learning.library.entity.Book;
import com.learning.library.util.Isbn;

public final class IsbnEquals implements BookSearchStrategy {
    private final String isbn;

    public IsbnEquals(String isbn) {
        this.isbn = Isbn.normalize(isbn);
    }

    @Override
    public boolean matches(Book book) {
        return book.isbn().equals(isbn);
    }
}
