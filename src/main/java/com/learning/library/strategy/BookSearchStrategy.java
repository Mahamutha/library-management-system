package com.learning.library.strategy;

import com.learning.library.entity.Book;

public interface BookSearchStrategy {
    boolean matches(Book book);

    /** Matches an edition whose title or author contains the query. */
    static BookSearchStrategy keyword(String query) {
        BookSearchStrategy title = new TitleContains(query);
        BookSearchStrategy author = new AuthorContains(query);
        return book -> title.matches(book) || author.matches(book);
    }
}
