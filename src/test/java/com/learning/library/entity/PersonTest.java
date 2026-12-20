package com.learning.library.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.learning.library.enums.MembershipType;
import org.junit.jupiter.api.Test;

class PersonTest {
    @Test
    void displayNameIsPolymorphicThroughPersonReferences() {
        Person patron = new Patron(1, "Ada", "Lee", null, MembershipType.PREMIUM, true);
        Person librarian = new Librarian(2, "Bo", "Kim", null, "E-7");

        assertEquals("Ada Lee (PREMIUM)", patron.getDisplayName());
        assertEquals("Bo Kim (Librarian E-7)", librarian.getDisplayName());
    }

    @Test
    void librarianEqualityAndHashIncludeEmployeeCode() {
        Person librarian = new Librarian(2, "Bo", "Kim", "555", "E-7");
        Person same = new Librarian(2, "Bo", "Kim", "555", "E-7");
        Person otherCode = new Librarian(2, "Bo", "Kim", "555", "E-8");
        Person patronWithSameIdentity = new Patron(2, "Bo", "Kim", "555", MembershipType.BASIC, true);

        assertEquals(librarian, same);
        assertEquals(librarian.hashCode(), same.hashCode());
        assertNotEquals(librarian, otherCode);
        assertNotEquals(librarian, patronWithSameIdentity);
        assertNotEquals(patronWithSameIdentity, librarian);
    }
}
