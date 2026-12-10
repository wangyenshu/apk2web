package android.content.pm;

import java.util.Objects;

/** @hide AOSP's UserPackage: a user id and a package name, as a key. */
public final class UserPackage {
    public final int userId;
    public final String packageName;

    private UserPackage(int userId, String packageName) {
        this.userId = userId;
        this.packageName = packageName;
    }

    public static UserPackage of(int userId, String packageName) {
        return new UserPackage(userId, packageName);
    }

    @Override public boolean equals(Object obj) {
        if (!(obj instanceof UserPackage)) return false;
        UserPackage other = (UserPackage) obj;
        return userId == other.userId && Objects.equals(packageName, other.packageName);
    }

    @Override public int hashCode() { return 31 * userId + Objects.hashCode(packageName); }

    @Override public String toString() { return "UserPackage[" + userId + "/" + packageName + "]"; }
}
