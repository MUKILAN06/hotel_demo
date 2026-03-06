import React from "react"
import moment from "moment"
import {
	cancelBooking,
	approveCancellation,
	confirmBooking,
	checkInBooking,
	checkOutBooking,
	getAllBookings
} from "../utils/ApiFunctions"

const STATUS_COLORS = {
	REQUESTED: "badge bg-info text-dark",
	CONFIRMED: "badge bg-success",
	CHECKED_IN: "badge bg-primary",
	CHECKED_OUT: "badge bg-dark",
	CANCEL_REQUESTED: "badge bg-warning text-dark",
	CANCELLED: "badge bg-danger"
}

const BookingsTable = ({ bookingInfo, setBookingInfo }) => {

	const refreshBookings = async () => {
		try {
			const data = await getAllBookings()
			setBookingInfo(data)
		} catch (error) {
			alert(error.message)
		}
	}

	const handleCancelBooking = async (bookingId) => {
		if (!window.confirm("Force cancel this booking?")) return
		try {
			await cancelBooking(bookingId)
			await refreshBookings()
		} catch (error) {
			alert(error.message)
		}
	}

	const handleApproveCancellation = async (bookingId) => {
		if (!window.confirm("Approve this cancellation request?")) return
		try {
			await approveCancellation(bookingId)
			await refreshBookings()
		} catch (error) {
			alert(error.message)
		}
	}

	const handleConfirmBooking = async (bookingId) => {
		try {
			await confirmBooking(bookingId)
			await refreshBookings()
		} catch (error) {
			alert(error.message)
		}
	}

	const handleCheckIn = async (bookingId) => {
		try {
			await checkInBooking(bookingId)
			await refreshBookings()
		} catch (error) {
			alert(error.message)
		}
	}

	const handleCheckOut = async (bookingId) => {
		try {
			await checkOutBooking(bookingId)
			await refreshBookings()
		} catch (error) {
			alert(error.message)
		}
	}

	return (
		<section className="p-4">
			<table className="table table-bordered table-hover shadow">
				<thead className="table-dark">
					<tr className="text-center">
						<th>#</th>
						<th>Booking ID</th>
						<th>Room</th>
						<th>Room Type</th>
						<th>Check-In</th>
						<th>Check-Out</th>
						<th>Guest Name</th>
						<th>Guest Email</th>
						<th>Adults</th>
						<th>Children</th>
						<th>Confirmation Code</th>
						<th>Total Amount</th>
						<th>Status</th>
						<th style={{ minWidth: "200px" }}>Actions</th>
					</tr>
				</thead>
				<tbody className="text-center align-middle">
					{bookingInfo.map((booking, index) => (
						<tr key={booking.id}>
							<td>{index + 1}</td>
							<td>{booking.id}</td>
							<td>{booking.room?.id}</td>
							<td>{booking.room?.roomType}</td>
							<td>
								{moment(booking.checkInDate).format("MMM Do, YYYY")}
							</td>
							<td>
								{moment(booking.checkOutDate).format("MMM Do, YYYY")}
							</td>
							<td>{booking.guestName}</td>
							<td>{booking.guestEmail}</td>
							<td>{booking.numOfAdults}</td>
							<td>{booking.numOfChildren}</td>
							<td>{booking.bookingConfirmationCode}</td>
							<td>
								{booking.totalAmount ? `$${booking.totalAmount}` : "-"}
							</td>
							<td>
								<span className={STATUS_COLORS[booking.status] || "badge bg-secondary"}>
									{booking.status || "UNKNOWN"}
								</span>
							</td>
							<td>
								<div className="d-flex flex-wrap justify-content-center gap-1">
									{booking.status === "REQUESTED" && (
										<button
											className="btn btn-success btn-sm"
											onClick={() => handleConfirmBooking(booking.id)}>
											Confirm
										</button>
									)}
									{booking.status === "CONFIRMED" && (
										<button
											className="btn btn-primary btn-sm"
											onClick={() => handleCheckIn(booking.id)}>
											Check-In
										</button>
									)}
									{booking.status === "CHECKED_IN" && (
										<button
											className="btn btn-dark btn-sm"
											onClick={() => handleCheckOut(booking.id)}>
											Check-Out
										</button>
									)}
									{booking.status === "CANCEL_REQUESTED" && (
										<button
											className="btn btn-warning btn-sm"
											onClick={() => handleApproveCancellation(booking.id)}>
											Approve Cancel
										</button>
									)}
									{booking.status !== "CANCELLED" && booking.status !== "CHECKED_OUT" && (
										<button
											className="btn btn-danger btn-sm"
											onClick={() => handleCancelBooking(booking.id)}>
											Force Cancel
										</button>
									)}
								</div>
							</td>
						</tr>
					))}
				</tbody>
			</table>
			{bookingInfo.length === 0 && <p className="text-center">No bookings found.</p>}
		</section>
	)
}

export default BookingsTable
