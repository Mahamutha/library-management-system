package com.learning.library.entity;

import java.util.Objects;

public final class Librarian extends Person {
    private final String employeeCode;

    public Librarian(int id, String firstName, String lastName, String phone, String employeeCode) {
        super(id, firstName, lastName, phone);
        this.employeeCode = employeeCode;
    }

    public String employeeCode() {
        return employeeCode;
    }

    @Override
    public String getDisplayName() {
        return super.getDisplayName() + " (Librarian " + employeeCode + ")";
    }

    @Override
    public boolean equals(Object other) {
        return super.equals(other)
                && other instanceof Librarian librarian
                && employeeCode.equals(librarian.employeeCode);
    }

    @Override
    public int hashCode() {
        return 31 * super.hashCode() + Objects.hashCode(employeeCode);
    }
}
