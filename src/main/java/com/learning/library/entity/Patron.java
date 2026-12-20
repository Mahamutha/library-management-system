package com.learning.library.entity;

import com.learning.library.enums.MembershipType;

public final class Patron extends Person {
    private final MembershipType membershipType;
    private final boolean active;

    public Patron(int id, String firstName, String lastName, String phone,
                  MembershipType membershipType, boolean active) {
        super(id, firstName, lastName, phone);
        this.membershipType = membershipType;
        this.active = active;
    }

    public MembershipType membershipType() {
        return membershipType;
    }

    public boolean active() {
        return active;
    }

    @Override
    public String getDisplayName() {
        return super.getDisplayName() + " (" + membershipType + ")";
    }

    @Override
    public boolean equals(Object other) {
        return super.equals(other)
                && other instanceof Patron patron
                && membershipType == patron.membershipType
                && active == patron.active;
    }

    @Override
    public int hashCode() {
        return 31 * super.hashCode() + membershipType.hashCode() + (active ? 1 : 0);
    }
}
