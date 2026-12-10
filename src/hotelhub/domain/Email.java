package hotelhub.domain;

import java.util.regex.Pattern;

public final class Email {
    private static final Pattern ADDRESS = Pattern.compile(
            "[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+(?:\\.[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+)*"
                    + "@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?"
                    + "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+");

    private final String value;

    public Email(String value) {
        if (value == null || value.length() > 254 || !ADDRESS.matcher(value).matches()
                || value.indexOf('@') > 64) {
            throw new IllegalArgumentException("Invalid email");
        }

        this.value = value;
    }

    public String getValue() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
