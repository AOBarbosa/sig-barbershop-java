package br.ufrn.sigbarbershop.domain;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.ufrn.sigbarbershop.domain.ResponseMasking.PersonVisibility;
import org.junit.jupiter.api.Test;

class AccessPolicyTest {

    private static final Role ANON = Role.ANONYMOUS;
    private static final Role CLI = Role.CLIENT;
    private static final Role STF = Role.STAFF;
    private static final Role ADM = Role.ADMIN;

    @Test
    void roleResolverPriority() {
        assertEquals(ADM, RoleResolver.resolve(true, true, true, true));
        assertEquals(STF, RoleResolver.resolve(false, true, false, true));
        assertEquals(STF, RoleResolver.resolve(false, false, true, false));
        assertEquals(CLI, RoleResolver.resolve(false, false, false, true));
        ForbiddenException e = assertThrows(ForbiddenException.class,
                () -> RoleResolver.resolve(false, false, false, false));
        assertEquals("Pessoa sem papel de acesso definido", e.detail());
        assertEquals(403, e.status());
    }

    @Test
    void roleClaimsAndLevels() {
        assertNull(ANON.claim());
        assertEquals("cliente", CLI.claim());
        assertEquals("funcionario", STF.claim());
        assertEquals("admin", ADM.claim());
        assertEquals(true, ADM.atLeast(STF));
        assertEquals(true, STF.atLeast(CLI));
        assertEquals(false, CLI.atLeast(STF));
        assertEquals(false, ANON.isAuthenticated());
    }

    @Test
    void requireStaffMatrix() {
        assertEquals(401, assertThrows(UnauthorizedException.class, () -> AccessPolicy.requireStaff(ANON)).status());
        ForbiddenException e = assertThrows(ForbiddenException.class, () -> AccessPolicy.requireStaff(CLI));
        assertEquals("Acesso restrito a funcionarios", e.detail());
        assertDoesNotThrow(() -> AccessPolicy.requireStaff(STF));
        assertDoesNotThrow(() -> AccessPolicy.requireStaff(ADM));
    }

    @Test
    void requireAdminMatrix() {
        assertThrows(UnauthorizedException.class, () -> AccessPolicy.requireAdmin(ANON));
        assertEquals("Acesso restrito a administradores",
                assertThrows(ForbiddenException.class, () -> AccessPolicy.requireAdmin(CLI)).detail());
        assertThrows(ForbiddenException.class, () -> AccessPolicy.requireAdmin(STF));
        assertDoesNotThrow(() -> AccessPolicy.requireAdmin(ADM));
    }

    @Test
    void requireAuthenticated() {
        assertEquals("Nao autenticado",
                assertThrows(UnauthorizedException.class, () -> AccessPolicy.requireAuthenticated(ANON)).detail());
        assertDoesNotThrow(() -> AccessPolicy.requireAuthenticated(CLI));
    }

    @Test
    void ownerOrStaff() {
        assertThrows(UnauthorizedException.class, () -> AccessPolicy.requireOwnerOrStaff(ANON, 1, 1));
        assertDoesNotThrow(() -> AccessPolicy.requireOwnerOrStaff(CLI, 5, 5));
        assertEquals("Acesso restrito ao proprio cliente ou a funcionarios",
                assertThrows(ForbiddenException.class, () -> AccessPolicy.requireOwnerOrStaff(CLI, 5, 6)).detail());
        assertDoesNotThrow(() -> AccessPolicy.requireOwnerOrStaff(STF, 5, 6));
        assertDoesNotThrow(() -> AccessPolicy.requireOwnerOrStaff(ADM, 5, 6));
    }

    @Test
    void selfBooking() {
        assertThrows(UnauthorizedException.class, () -> AccessPolicy.requireSelfBooking(ANON, 1, 1));
        assertDoesNotThrow(() -> AccessPolicy.requireSelfBooking(CLI, 5, 5));
        assertEquals("Cliente so pode agendar atendimento para si mesmo",
                assertThrows(ForbiddenException.class, () -> AccessPolicy.requireSelfBooking(CLI, 5, 6)).detail());
        assertDoesNotThrow(() -> AccessPolicy.requireSelfBooking(STF, 5, 6));
    }

    @Test
    void adminFlagRuleP1() {
        assertDoesNotThrow(() -> AccessPolicy.requireAdminToTouchAdminFlag(STF, false));
        assertDoesNotThrow(() -> AccessPolicy.requireAdminToTouchAdminFlag(ANON, false));
        assertThrows(ForbiddenException.class, () -> AccessPolicy.requireAdminToTouchAdminFlag(STF, true));
        assertThrows(UnauthorizedException.class, () -> AccessPolicy.requireAdminToTouchAdminFlag(ANON, true));
        assertDoesNotThrow(() -> AccessPolicy.requireAdminToTouchAdminFlag(ADM, true));
    }

    @Test
    void maskingAdminOnlyFields() {
        assertEquals("40.0", ResponseMasking.adminOnly(ADM, "40.0"));
        assertNull(ResponseMasking.adminOnly(STF, "40.0"));
        assertNull(ResponseMasking.adminOnly(CLI, "40.0"));
        assertNull(ResponseMasking.adminOnly(ANON, "40.0"));
        assertNull(ResponseMasking.<String>adminOnly(ADM, null));
    }

    @Test
    void personVisibilityMatrix() {
        for (Role r : new Role[] {STF, ADM}) {
            assertEquals(PersonVisibility.FULL, ResponseMasking.personVisibility(r, true));
            assertEquals(PersonVisibility.FULL, ResponseMasking.personVisibility(r, false));
        }
        for (Role r : new Role[] {ANON, CLI}) {
            assertEquals(PersonVisibility.MASKED, ResponseMasking.personVisibility(r, true));
            assertEquals(PersonVisibility.HIDDEN, ResponseMasking.personVisibility(r, false));
        }
    }
}
