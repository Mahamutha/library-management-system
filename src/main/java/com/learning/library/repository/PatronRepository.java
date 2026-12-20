package com.learning.library.repository;

import com.learning.library.entity.Patron;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class PatronRepository {
    private final Map<Integer, Patron> patrons = new LinkedHashMap<>();
    private int lastId;

    public int nextId() {
        return ++lastId;
    }

    public void save(Patron patron) {
        patrons.put(patron.id(), patron);
    }

    public Optional<Patron> find(int patronId) {
        return Optional.ofNullable(patrons.get(patronId));
    }

    public List<Patron> all() {
        return List.copyOf(patrons.values());
    }
}
