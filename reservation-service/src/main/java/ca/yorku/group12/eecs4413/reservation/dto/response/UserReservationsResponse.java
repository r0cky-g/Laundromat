package ca.yorku.group12.eecs4413.reservation.dto.response;

import java.util.List;

public class UserReservationsResponse {
	
	private List<ReservationResponse> pending;
    private List<ReservationResponse> confirmed;
    private List<ReservationResponse> cancelled;
    private List<ReservationResponse> finished;
	
    public UserReservationsResponse(List<ReservationResponse> pending, List<ReservationResponse> confirmed, List<ReservationResponse> cancelled, List<ReservationResponse> finished) {
		this.pending = pending;
		this.confirmed = confirmed;
		this.cancelled = cancelled;
		this.finished = finished;
	}

	public List<ReservationResponse> getPending() {
		return pending;
	}

	public void setPending(List<ReservationResponse> pending) {
		this.pending = pending;
	}

	public List<ReservationResponse> getConfirmed() {
		return confirmed;
	}

	public void setConfirmed(List<ReservationResponse> confirmed) {
		this.confirmed = confirmed;
	}

	public List<ReservationResponse> getCancelled() {
		return cancelled;
	}

	public void setCancelled(List<ReservationResponse> cancelled) {
		this.cancelled = cancelled;
	}

	public List<ReservationResponse> getFinished() {
		return finished;
	}

	public void setFinished(List<ReservationResponse> finished) {
		this.finished = finished;
	}
}
