package com.shadowman.inventory.model;

import java.util.Objects;

/** Outcome of a stock reservation: either reserved with an id, or refused with a reason. */
public final class Reservation {

    private final boolean reserved;
    private final String reservationId;
    private final String reason;

    public Reservation(boolean reserved, String reservationId, String reason) {
        this.reserved = reserved;
        this.reservationId = reservationId;
        this.reason = reason;
    }

    public boolean isReserved() {
        return reserved;
    }

    public String getReservationId() {
        return reservationId;
    }

    public String getReason() {
        return reason;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Reservation)) {
            return false;
        }
        Reservation other = (Reservation) o;
        return reserved == other.reserved
                && Objects.equals(reservationId, other.reservationId)
                && Objects.equals(reason, other.reason);
    }

    @Override
    public int hashCode() {
        return Objects.hash(reserved, reservationId, reason);
    }

    @Override
    public String toString() {
        return "Reservation{reserved=" + reserved + ", reservationId='" + reservationId
                + "', reason='" + reason + "'}";
    }
}
