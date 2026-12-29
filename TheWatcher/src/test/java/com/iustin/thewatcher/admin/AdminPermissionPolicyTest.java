package com.iustin.thewatcher.admin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminPermissionPolicyTest {
    @Test
    void requiresOperatorLevelFour() {
        assertFalse(AdminPermissionPolicy.isAuthorized(0));
        assertFalse(AdminPermissionPolicy.isAuthorized(3));
        assertTrue(AdminPermissionPolicy.isAuthorized(4));
        assertTrue(AdminPermissionPolicy.isAuthorized(5));
    }

    @Test
    void preservesForgePermissionCheckResult() {
        assertFalse(AdminPermissionPolicy.isAuthorized(false));
        assertTrue(AdminPermissionPolicy.isAuthorized(true));
    }
}
