package com.learning.library.view;

import com.learning.library.entity.Book;
import com.learning.library.enums.CopyState;
import java.util.List;

public record EditionView(Book book, List<CopyView> copies) {
    public EditionView {
        copies = List.copyOf(copies);
    }

    public int count(CopyState state) {
        return (int) copies.stream().filter(copy -> copy.state() == state).count();
    }

    public int availableCount() {
        return count(CopyState.AVAILABLE);
    }

    public int circulatingCount() {
        return availableCount() + count(CopyState.BORROWED);
    }
}
