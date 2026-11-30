package br.com.payroll.portability.schedule.domain;

public enum InstallmentStatus {
    OPEN,
    RESERVED,
    PORTED,
    CLOSED,
    /** Presente localmente, mas ausente na última agenda autorizada da Central. */
    UNAVAILABLE;

    public boolean isReservable() {
        return this == OPEN;
    }
}
