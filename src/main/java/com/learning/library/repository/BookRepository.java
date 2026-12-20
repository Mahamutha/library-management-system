package com.learning.library.repository;

import com.learning.library.entity.Book;
import com.learning.library.entity.BookCopy;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class BookRepository {
    private final Map<Integer, Book> books = new LinkedHashMap<>();
    private final Map<Integer, BookCopy> copies = new LinkedHashMap<>();
    private final Map<String, Integer> bookIdByIsbn = new HashMap<>();
    private int lastBookId;
    private int lastCopyId;

    public int nextBookId() {
        return ++lastBookId;
    }

    public int nextCopyId() {
        return ++lastCopyId;
    }

    public void save(Book book) {
        books.put(book.bookId(), book);
        bookIdByIsbn.put(book.isbn(), book.bookId());
    }

    public void save(BookCopy copy) {
        copies.put(copy.copyId(), copy);
    }

    public Optional<Book> findBook(int bookId) {
        return Optional.ofNullable(books.get(bookId));
    }

    public Optional<BookCopy> findCopy(int copyId) {
        return Optional.ofNullable(copies.get(copyId));
    }

    public Optional<Book> findBookByIsbn(String isbn) {
        return Optional.ofNullable(bookIdByIsbn.get(isbn)).map(books::get);
    }

    /** Returns a snapshot in insertion (ascending ID) order. */
    public List<Book> allBooks() {
        return List.copyOf(books.values());
    }

    /** Returns a snapshot in insertion (ascending ID) order. */
    public List<BookCopy> allCopies() {
        return List.copyOf(copies.values());
    }
}
