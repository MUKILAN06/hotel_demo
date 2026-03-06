package com.avin.HotelBookingApplication.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import com.avin.HotelBookingApplication.exception.InvalidBookingRequestException;
import com.avin.HotelBookingApplication.exception.ResourceNotFoundException;
import com.avin.HotelBookingApplication.model.BookedRoom;
import com.avin.HotelBookingApplication.model.BookingStatus;
import com.avin.HotelBookingApplication.model.Room;
import com.avin.HotelBookingApplication.model.RoomStatus;
import com.avin.HotelBookingApplication.repository.BookingRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BookingService implements IBookingService {
    private final BookingRepository bookingRepository;
    private final IRoomService roomService;

    @Override
    public List<BookedRoom> getAllBookings() {
        return bookingRepository.findAll();
    }

    @Override
    public List<BookedRoom> getBookingsByUserEmail(String email) {
        return bookingRepository.findByGuestEmail(email);
    }

    /**
     * CUSTOMER: Request cancellation (REQUESTED/CONFIRMED → CANCEL_REQUESTED).
     * Admin must approve before it becomes CANCELLED.
     */
    public BookedRoom requestCancellation(Long bookingId) {
        BookedRoom booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (booking.getStatus() == BookingStatus.CHECKED_IN) {
            throw new InvalidBookingRequestException("Cannot request cancellation after check-in.");
        }
        if (booking.getStatus() == BookingStatus.CHECKED_OUT) {
            throw new InvalidBookingRequestException("Cannot request cancellation after check-out.");
        }
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new InvalidBookingRequestException("Booking is already cancelled.");
        }
        if (booking.getStatus() == BookingStatus.CANCEL_REQUESTED) {
            throw new InvalidBookingRequestException("Cancellation already requested. Waiting for admin approval.");
        }

        booking.setStatus(BookingStatus.CANCEL_REQUESTED);
        return bookingRepository.save(booking);
    }

    /**
     * ADMIN: Approve a cancellation request (CANCEL_REQUESTED → CANCELLED).
     */
    public BookedRoom approveCancellation(Long bookingId) {
        BookedRoom booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (booking.getStatus() != BookingStatus.CANCEL_REQUESTED) {
            throw new InvalidBookingRequestException(
                    "Booking does not have a pending cancellation request. Status: " + booking.getStatus());
        }

        booking.setStatus(BookingStatus.CANCELLED);
        Room room = booking.getRoom();
        room.setBooked(false);
        return bookingRepository.save(booking);
    }

    /**
     * ADMIN: Force cancel any booking (except CHECKED_OUT).
     */
    @Override
    public void cancelBooking(Long bookingId) {
        BookedRoom booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (booking.getStatus() == BookingStatus.CHECKED_OUT) {
            throw new InvalidBookingRequestException("Cannot cancel a booking that is already checked out.");
        }
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new InvalidBookingRequestException("Booking is already cancelled.");
        }

        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
    }

    /**
     * ADMIN: Confirm a REQUESTED booking.
     * Validates no overlapping CONFIRMED/CHECKED_IN bookings exist.
     */
    public BookedRoom confirmBooking(Long bookingId) {
        BookedRoom booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (booking.getStatus() != BookingStatus.REQUESTED) {
            throw new InvalidBookingRequestException(
                    "Only REQUESTED bookings can be confirmed. Current status: " + booking.getStatus());
        }

        Room room = booking.getRoom();
        boolean hasConflict = room.getBookings().stream()
                .filter(b -> !b.getBookingId().equals(bookingId))
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED || b.getStatus() == BookingStatus.CHECKED_IN)
                .anyMatch(b -> !(booking.getCheckOutDate().isBefore(b.getCheckInDate()) ||
                        booking.getCheckInDate().isAfter(b.getCheckOutDate())));

        if (hasConflict) {
            throw new InvalidBookingRequestException(
                    "Cannot confirm: overlapping booking already exists for this room.");
        }

        booking.setStatus(BookingStatus.CONFIRMED);
        return bookingRepository.save(booking);
    }

    /**
     * ADMIN: Mark a CONFIRMED booking as CHECKED_IN.
     */
    public BookedRoom checkIn(Long bookingId) {
        BookedRoom booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new InvalidBookingRequestException(
                    "Only CONFIRMED bookings can be checked in. Current status: " + booking.getStatus());
        }

        booking.setStatus(BookingStatus.CHECKED_IN);
        return bookingRepository.save(booking);
    }

    /**
     * ADMIN: Mark a CHECKED_IN booking as CHECKED_OUT.
     */
    public BookedRoom checkOut(Long bookingId) {
        BookedRoom booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (booking.getStatus() != BookingStatus.CHECKED_IN) {
            throw new InvalidBookingRequestException(
                    "Only CHECKED_IN bookings can be checked out. Current status: " + booking.getStatus());
        }

        booking.setStatus(BookingStatus.CHECKED_OUT);
        Room room = booking.getRoom();
        room.setBooked(false);
        bookingRepository.save(booking);
        return booking;
    }

    @Override
    public List<BookedRoom> getAllBookingsByRoomId(Long roomId) {
        return bookingRepository.findByRoomId(roomId);
    }

    /**
     * CUSTOMER: Save a new booking (status = REQUESTED by default).
     * Business rules:
     * - checkOutDate must be after checkInDate
     * - Room must be AVAILABLE
     * - No overlapping CONFIRMED/CHECKED_IN bookings
     * - totalAmount auto-calculated
     */
    @Override
    public String saveBooking(Long roomId, BookedRoom bookingRequest) {
        if (bookingRequest.getCheckOutDate().isBefore(bookingRequest.getCheckInDate()) ||
                bookingRequest.getCheckOutDate().isEqual(bookingRequest.getCheckInDate())) {
            throw new InvalidBookingRequestException("Check-out date must be after check-in date.");
        }

        Room room = roomService.getRoomById(roomId).get();

        if (room.getStatus() != null && room.getStatus() != RoomStatus.AVAILABLE) {
            throw new InvalidBookingRequestException(
                    "Room is not available for booking. Current status: " + room.getStatus());
        }

        boolean hasConflict = room.getBookings().stream()
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED || b.getStatus() == BookingStatus.CHECKED_IN)
                .anyMatch(b -> !(bookingRequest.getCheckOutDate().isBefore(b.getCheckInDate()) ||
                        bookingRequest.getCheckInDate().isAfter(b.getCheckOutDate())));

        if (hasConflict) {
            throw new InvalidBookingRequestException(
                    "Room is not available for the selected dates due to an existing booking.");
        }

        bookingRequest.calculateTotalAmount(room.getRoomPrice());
        room.addBooking(bookingRequest);
        bookingRepository.save(bookingRequest);
        return bookingRequest.getBookingConfirmationCode();
    }

    @Override
    public BookedRoom findByBookingConfirmationCode(String confirmationCode) {
        return bookingRepository.findByBookingConfirmationCode(confirmationCode)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No booking found with booking code: " + confirmationCode));
    }
}
