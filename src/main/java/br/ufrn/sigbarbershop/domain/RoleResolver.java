package br.ufrn.sigbarbershop.domain;

/** Derives the role of a person: admin > (barber or cashier -> staff) > client > none (403). */
public final class RoleResolver {

    private RoleResolver() {
    }

    //@ public normal_behavior
    //@   requires isAdmin || isBarber || isCashier || isClient;
    //@   ensures isAdmin ==> \result == Role.ADMIN;
    //@   ensures !isAdmin && (isBarber || isCashier) ==> \result == Role.STAFF;
    //@   ensures !isAdmin && !isBarber && !isCashier ==> \result == Role.CLIENT;
    //@ also
    //@ public exceptional_behavior
    //@   requires !isAdmin && !isBarber && !isCashier && !isClient;
    //@   signals_only ForbiddenException;
    //@ pure
    public static Role resolve(boolean isAdmin, boolean isBarber, boolean isCashier, boolean isClient) {
        if (isAdmin) {
            return Role.ADMIN;
        }
        if (isBarber || isCashier) {
            return Role.STAFF;
        }
        if (isClient) {
            return Role.CLIENT;
        }
        throw new ForbiddenException(DomainMessages.NO_ROLE);
    }
}
