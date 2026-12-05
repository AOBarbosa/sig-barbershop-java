package br.ufrn.sigbarbershop.domain;

/**
 * Pure access rules (MIGRATION_PLAN §4.2). Anonymous callers hitting a protected resource get 401;
 * authenticated callers without permission get 403.
 */
public final class AccessPolicy {

    private AccessPolicy() {
    }

    //@ public normal_behavior
    //@   requires role != null && role != Role.ANONYMOUS;
    //@ also
    //@ public exceptional_behavior
    //@   requires role == Role.ANONYMOUS;
    //@   signals_only UnauthorizedException;
    //@ pure
    public static void requireAuthenticated(Role role) {
        if (!role.isAuthenticated()) {
            throw new UnauthorizedException(DomainMessages.NOT_AUTHENTICATED);
        }
    }

    // "role != ANONYMOUS" is implied by atLeast(STAFF), but the prover does not see the levels of
    // the enum constants, so it is stated explicitly (docs/jml-notes.md R27).
    //@ public normal_behavior
    //@   requires role != null && role != Role.ANONYMOUS && role.atLeast(Role.STAFF);
    //@ also
    //@ public exceptional_behavior
    //@   requires role != null && !role.atLeast(Role.STAFF);
    //@   signals_only UnauthorizedException, ForbiddenException;
    //@ pure
    public static void requireStaff(Role role) {
        requireAuthenticated(role);
        if (!role.atLeast(Role.STAFF)) {
            throw new ForbiddenException(DomainMessages.STAFF_ONLY);
        }
    }

    //@ public normal_behavior
    //@   requires role != null && role == Role.ADMIN;
    //@ also
    //@ public exceptional_behavior
    //@   requires role != null && role != Role.ADMIN;
    //@   signals_only UnauthorizedException, ForbiddenException;
    //@ pure
    public static void requireAdmin(Role role) {
        requireAuthenticated(role);
        if (role != Role.ADMIN) {
            throw new ForbiddenException(DomainMessages.ADMIN_ONLY);
        }
    }

    /** Clients may only access their own data (appointments, points); staff may access any. */
    //@ requires role != null;
    //@ signals_only UnauthorizedException, ForbiddenException;
    //@ pure
    public static void requireOwnerOrStaff(Role role, int actorPersonId, int ownerPersonId) {
        requireAuthenticated(role);
        if (!role.atLeast(Role.STAFF) && actorPersonId != ownerPersonId) {
            throw new ForbiddenException(DomainMessages.OWNER_OR_STAFF_ONLY);
        }
    }

    /** A client may only book appointments for themselves; staff may book for anyone. */
    //@ requires role != null;
    //@ signals_only UnauthorizedException, ForbiddenException;
    //@ pure
    public static void requireSelfBooking(Role role, int actorPersonId, int clientPersonId) {
        requireAuthenticated(role);
        if (!role.atLeast(Role.STAFF) && actorPersonId != clientPersonId) {
            throw new ForbiddenException(DomainMessages.CLIENT_SELF_BOOKING_ONLY);
        }
    }

    /** P1: creating or changing a person with admin=true (or changing the admin field) requires admin. */
    //@ requires role != null;
    //@ signals_only UnauthorizedException, ForbiddenException;
    //@ pure
    public static void requireAdminToTouchAdminFlag(Role role, boolean touchesAdminFlag) {
        if (touchesAdminFlag) {
            requireAdmin(role);
        }
    }
}
