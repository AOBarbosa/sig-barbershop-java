package br.ufrn.sigbarbershop.domain;

/**
 * Sale state machine (fix P2). ABERTA -> {PAGA, CANCELADA}; PAGA -> {ESTORNADA};
 * CANCELADA and ESTORNADA are terminal.
 */
public enum SaleStatus {
    ABERTA, PAGA, CANCELADA, ESTORNADA;

    //@ public normal_behavior
    //@   requires next != null;
    //@   ensures \result == ((this == ABERTA && (next == PAGA || next == CANCELADA))
    //@                    || (this == PAGA && next == ESTORNADA));
    //@ pure
    public boolean canTransitionTo(SaleStatus next) {
        switch (this) {
            case ABERTA:
                return next == PAGA || next == CANCELADA;
            case PAGA:
                return next == ESTORNADA;
            default:
                return false;
        }
    }

    //@ public normal_behavior
    //@   ensures \result == (this == CANCELADA || this == ESTORNADA);
    //@ pure
    public boolean isTerminal() {
        return this == CANCELADA || this == ESTORNADA;
    }

    /** Open = items can still be added or removed: only ABERTA. */
    //@ public normal_behavior
    //@   ensures \result == (this == ABERTA);
    //@ pure
    public boolean isOpen() {
        return this == ABERTA;
    }
}
