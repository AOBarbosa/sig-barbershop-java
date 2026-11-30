package br.ufrn.sigbarbershop.domain;

/**
 * Appointment state machine (fix P2). AGENDADO -> {EM_EXECUCAO, CANCELADO};
 * EM_EXECUCAO -> {CONCLUIDO, CANCELADO}; CONCLUIDO and CANCELADO are terminal.
 */
public enum AppointmentStatus {
    AGENDADO, EM_EXECUCAO, CONCLUIDO, CANCELADO;

    //@ public normal_behavior
    //@   requires next != null;
    //@   ensures \result == ((this == AGENDADO && (next == EM_EXECUCAO || next == CANCELADO))
    //@                    || (this == EM_EXECUCAO && (next == CONCLUIDO || next == CANCELADO)));
    //@ pure
    public boolean canTransitionTo(AppointmentStatus next) {
        switch (this) {
            case AGENDADO:
                return next == EM_EXECUCAO || next == CANCELADO;
            case EM_EXECUCAO:
                return next == CONCLUIDO || next == CANCELADO;
            default:
                return false;
        }
    }

    //@ public normal_behavior
    //@   ensures \result == (this == CONCLUIDO || this == CANCELADO);
    //@ pure
    public boolean isTerminal() {
        return this == CONCLUIDO || this == CANCELADO;
    }

    /** Open = not terminal (services can still be added or removed, P7a). */
    //@ public normal_behavior
    //@   ensures \result == !isTerminal();
    //@ pure
    public boolean isOpen() {
        return !isTerminal();
    }
}
