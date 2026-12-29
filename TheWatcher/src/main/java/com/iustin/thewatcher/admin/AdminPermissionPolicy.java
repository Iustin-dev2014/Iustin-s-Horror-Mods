package com.iustin.thewatcher.admin;

/** Central permission-level policy for administrative Watcher operations. */
public final class AdminPermissionPolicy {
    public static final int REQUIRED_PERMISSION_LEVEL = 4;

    private AdminPermissionPolicy() {
        throw new IllegalStateException("Utility class");
    }

    public static boolean isAuthorized(int permissionLevel) {
        return permissionLevel >= REQUIRED_PERMISSION_LEVEL;
    }

    public static boolean isAuthorized(boolean hasRequiredPermission) {
        return hasRequiredPermission;
    }
}
