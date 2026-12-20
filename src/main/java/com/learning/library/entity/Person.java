package com.learning.library.entity;

import java.util.Objects;

public abstract class Person {
    private final int id;
    private final String firstName;
    private final String lastName;
    private final String phone;

    protected Person(int id, String firstName, String lastName, String phone) {
        this.id = id;
        this.firstName = firstName;
        this.lastName = lastName;
        this.phone = phone;
    }

    public int id() {
        return id;
    }

    public String firstName() {
        return firstName;
    }

    public String lastName() {
        return lastName;
    }

    /** Returns the phone number, or null when none was given. */
    public String phone() {
        return phone;
    }

    public String getDisplayName() {
        return firstName + " " + lastName;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Person person
                && getClass() == person.getClass()
                && id == person.id
                && firstName.equals(person.firstName)
                && lastName.equals(person.lastName)
                && Objects.equals(phone, person.phone);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, firstName, lastName, phone);
    }
}
