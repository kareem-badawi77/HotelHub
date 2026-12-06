package hotelhub.domain;

import java.util.Objects;

public final class Guest {

    private final String name;
    private final Email email;
    private final String phone;
    private final MembershipLevel membershipLevel;

    public Guest(String name, Email email, String phone,
                 MembershipLevel membershipLevel) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Guest name is required");
        }

        this.name = name;
        this.email = Objects.requireNonNull(email);
        this.phone = phone;
        this.membershipLevel =
                Objects.requireNonNull(membershipLevel);
    }

    public String getName() {
        return name;
    }

    public Email getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public MembershipLevel getMembershipLevel() {
        return membershipLevel;
    }

    public boolean hasPhone() {
        return phone != null && !phone.isBlank();
    }
}