package com.learning.library.service;

import com.learning.library.entity.Patron;
import com.learning.library.enums.MembershipType;
import com.learning.library.exception.EntityNotFoundException;
import com.learning.library.exception.InvalidInputException;
import com.learning.library.repository.PatronRepository;
import java.util.List;

public class PatronService {
    private final PatronRepository repository;

    public PatronService(PatronRepository repository) {
        this.repository = repository;
    }

    public Patron registerPatron(String firstName, String lastName, MembershipType type, String phone) {
        validate(firstName, lastName, type);
        Patron patron = build(repository.nextId(), firstName, lastName, type, phone, true);
        repository.save(patron);
        return patron;
    }

    public Patron updatePatron(int patronId, String firstName, String lastName, MembershipType type,
                               String phone) {
        Patron existing = findPatronById(patronId);
        validate(firstName, lastName, type);
        Patron updated = build(patronId, firstName, lastName, type, phone, existing.active());
        repository.save(updated);
        return updated;
    }

    public void deactivatePatron(int patronId) {
        Patron patron = findPatronById(patronId);
        if (!patron.active()) {
            throw new InvalidInputException("Patron " + patronId + " is already inactive.");
        }
        repository.save(new Patron(patronId, patron.firstName(), patron.lastName(), patron.phone(),
                patron.membershipType(), false));
    }

    public Patron findPatronById(int patronId) {
        return repository.find(patronId)
                .orElseThrow(() -> new EntityNotFoundException("Patron " + patronId + " was not found."));
    }

    public List<Patron> listPatrons() {
        return repository.all();
    }

    private static void validate(String firstName, String lastName, MembershipType type) {
        if (firstName == null || firstName.isBlank()) {
            throw new InvalidInputException("First name is required.");
        }
        if (lastName == null || lastName.isBlank()) {
            throw new InvalidInputException("Last name is required.");
        }
        if (type == null) {
            throw new InvalidInputException("Membership type is required.");
        }
    }

    private static Patron build(int id, String firstName, String lastName, MembershipType type,
                                String phone, boolean active) {
        String cleanPhone = phone == null || phone.isBlank() ? null : phone.trim();
        return new Patron(id, firstName.trim(), lastName.trim(), cleanPhone, type, active);
    }
}
