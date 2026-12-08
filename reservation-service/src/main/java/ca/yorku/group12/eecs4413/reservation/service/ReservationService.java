package ca.yorku.group12.eecs4413.reservation.service;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ca.yorku.group12.eecs4413.reservation.client.MachineClient;
import ca.yorku.group12.eecs4413.reservation.dto.MachineReservationDTO;
import ca.yorku.group12.eecs4413.reservation.dto.MachineStatus;
import ca.yorku.group12.eecs4413.reservation.dto.MachineViewDTO;
import ca.yorku.group12.eecs4413.reservation.dto.request.CreateReservationRequest;
import ca.yorku.group12.eecs4413.reservation.dto.response.ReservationResponse;
import ca.yorku.group12.eecs4413.reservation.dto.response.UserReservationsResponse;
import ca.yorku.group12.eecs4413.reservation.entity.Reservation;
import ca.yorku.group12.eecs4413.reservation.entity.ReservationStatus;
import ca.yorku.group12.eecs4413.reservation.exception.BadRequestException;
import ca.yorku.group12.eecs4413.reservation.exception.ConflictException;
import ca.yorku.group12.eecs4413.reservation.exception.NotFoundException;
import ca.yorku.group12.eecs4413.reservation.mapper.ReservationMapper;
import ca.yorku.group12.eecs4413.reservation.model.Price;
import ca.yorku.group12.eecs4413.reservation.repository.ReservationRepository;

@Service
public class ReservationService {
	
    private static final Duration MIN_DURATION = Duration.ofMinutes(30);
    private static final ZoneId ZONE = ZoneId.of("America/Toronto");
	
	private final ReservationRepository reserveRepo;
	private final ReservationMapper reserveMap;
	private final MachineClient machineClient;
	private final PricingService pricing;
    private final ApplicationEventPublisher events;
	
	public ReservationService(ReservationRepository reserveRepo, ReservationMapper reserveMap, MachineClient machineClient, PricingService pricing,
            ApplicationEventPublisher events) {
		this.reserveRepo = reserveRepo;
		this.reserveMap = reserveMap;
		this.machineClient = machineClient;
		this.pricing = pricing;
        this.events = events;
	}
	
	public List<MachineReservationDTO> getMachineSchedule(int machineId) {
		List<Reservation> reservations = reserveRepo.findByMachineIdAndStatusOrderByStartTimeDesc(machineId, ReservationStatus.CONFIRMED);

		return reserveMap.machineReservetoDtoList(reservations);
	}
	
	public ReservationResponse getUserReservation(long id, String accountId) {
	    return reserveRepo.findById(id)
	            .filter(r -> r.getAccountId().equals(accountId))
	            .map(reserveMap::toResponse)
	            .orElseThrow(() -> new NotFoundException("Reservation not found"));
	}
	
	public UserReservationsResponse listMyReservations(String accountId) {
	    return groupReservations(reserveRepo.findByAccountIdOrderByStartTimeDesc(accountId));
	}
	
	public UserReservationsResponse listAllReservations() {
	    return groupReservations(reserveRepo.findAllByOrderByStartTimeDesc());
	}
	
    public ReservationResponse createReservation(String accountId, CreateReservationRequest req) {
        validateTimes(req);

        MachineViewDTO machine = machineClient.findById(req.getMachineId())
                .orElseThrow(() -> new NotFoundException("Machine not found"));

        if (machine.getStatus() == MachineStatus.OUT_OF_SERVICE || machine.getStatus() == MachineStatus.MAINTENANCE)
            throw new ConflictException("Machine is not available");

        if (machine.getStatus() == MachineStatus.IN_USE) {
            Instant cycleEnd = machine.getCycleEndsAt();
            if (cycleEnd == null
                    || (req.getStartTime().isBefore(cycleEnd) && req.getEndTime().isAfter(Instant.now()))) {
                throw new ConflictException("That time slot overlaps the current cycle");
            }
        }

        // Reject a known conflict before inserting. The exclusion constraint still handles concurrent requests.
        if (reserveRepo.hasOverlappingReservation(machine.getId(), req.getStartTime(), req.getEndTime())) {
            throw new ConflictException("That time slot is already booked");
        }

        Price price = pricing.quote(req.getStartTime(), req.getEndTime());

        Reservation r = new Reservation();
        r.setAccountId(accountId);                         
        r.setMachineId(machine.getId());
        r.setMachineType(machine.getType());          
        r.setStartTime(req.getStartTime());
        r.setEndTime(req.getEndTime());
        r.setSubtotal(price.getSubtotal());
        r.setTaxRate(price.getTaxRate());
        r.setTaxAmount(price.getTaxAmount());
        r.setTotal(price.getTotal());
        r.setCurrency(price.getCurrency());
        r.setStatus(ReservationStatus.PENDING_PAYMENT);

        try {
            return reserveMap.toResponse(reserveRepo.saveAndFlush(r));
        } catch (DataIntegrityViolationException e) {
            if (isExclusionViolation(e))
                throw new ConflictException("That time slot is already booked");
            throw e;
        }
    }
    
    @Transactional
    // Confirm a pending reservation once payment succeeds.
    public void confirmAfterPayment(long id) {
        int updated = reserveRepo.confirmIfPending(id);
        Reservation reservation = reserveRepo.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found"));
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new ConflictException("Reservation is " + reservation.getStatus());
        }
        if (updated == 1) {
            events.publishEvent(new ReservationConfirmed(id, reservation.getAccountId(), reservation.getMachineId(),
                    reservation.getStartTime(), reservation.getEndTime()));
        }
    }

    // Use the current slot to find the account for a machine cycle.
    public Optional<String> findActiveAccountId(int machineId) {
        Instant now = Instant.now();
        return reserveRepo.findFirstByMachineIdAndStatusAndStartTimeLessThanEqualAndEndTimeGreaterThanOrderByStartTimeDesc(
                machineId, ReservationStatus.CONFIRMED, now, now).map(Reservation::getAccountId);
    }

    public record ReservationConfirmed(long reservationId, String accountId, int machineId,
            Instant startTime, Instant endTime) {}
	
    public record ReservationCancelled(long reservationId, String accountId, int machineId,
            Instant startTime, Instant endTime) {}

    @Transactional
    // Check who owns the booking and whether the scheduled time has started.
    public ReservationResponse cancel(long id, String accountId) {
	    Reservation r = reserveRepo.findById(id)
	            .filter(x -> x.getAccountId().equals(accountId))        
	            .orElseThrow(() -> new NotFoundException("Reservation not found"));

	    if (r.getStatus() == ReservationStatus.CANCELLED)
	        return reserveMap.toResponse(r);                          

	    if (r.getStatus() == ReservationStatus.FINISHED)
	        throw new ConflictException("Reservation is already finished");

	    if (!r.getStartTime().isAfter(Instant.now()))
	        throw new ConflictException("Cannot cancel a reservation that has already started");

        int updated = reserveRepo.cancelIfActive(id);
        Reservation cancelled = reserveRepo.findById(id).orElseThrow();
        if (cancelled.getStatus() != ReservationStatus.CANCELLED) {
            throw new ConflictException("Reservation is " + cancelled.getStatus());
        }
        if (updated == 1) {
            events.publishEvent(new ReservationCancelled(id, cancelled.getAccountId(), cancelled.getMachineId(),
                    cancelled.getStartTime(), cancelled.getEndTime()));
        }

        return reserveMap.toResponse(cancelled);
	}

    @Transactional
    public int expireUnpaid(Instant cutoff) {
        List<Reservation> stale = reserveRepo.findByStatusAndCreatedAtLessThanEqual(
                ReservationStatus.PENDING_PAYMENT, cutoff);
        int expired = 0;
        for (Reservation reservation : stale) {
            if (reservation.getId() == null) {
                continue;
            }
            // Payment may have confirmed the reservation since we read it.
            int updated = reserveRepo.cancelIfPending(reservation.getId());
            if (updated == 1) {
                events.publishEvent(new ReservationCancelled(reservation.getId(), reservation.getAccountId(),
                        reservation.getMachineId(), reservation.getStartTime(), reservation.getEndTime()));
                expired++;
            }
        }
        return expired;
    }
    
	private UserReservationsResponse groupReservations(List<Reservation> reservations) {
	    Map<ReservationStatus, List<ReservationResponse>> byStatus = reservations.stream()
	            .collect(Collectors.groupingBy(
	                    Reservation::getStatus,
	                    Collectors.mapping(reserveMap::toResponse, Collectors.toList())));

	    return new UserReservationsResponse(
	            byStatus.getOrDefault(ReservationStatus.PENDING_PAYMENT, List.of()),
	            byStatus.getOrDefault(ReservationStatus.CONFIRMED, List.of()),
	            byStatus.getOrDefault(ReservationStatus.CANCELLED, List.of()),
	            byStatus.getOrDefault(ReservationStatus.FINISHED, List.of()));
	}
	
    private void validateTimes(CreateReservationRequest req) {
        Instant start = req.getStartTime();
        Instant end = req.getEndTime();

        if (!end.isAfter(start)) throw new BadRequestException("End time must be after start time");
        
        if (start.isBefore(Instant.now())) throw new BadRequestException("Start time must be in the future");
        
        if (Duration.between(start, end).compareTo(MIN_DURATION) < 0) throw new BadRequestException("Minimum reservation is 30 minutes");
        
        if (!onHalfHour(start) || !onHalfHour(end)) throw new BadRequestException("Reservations must start and end on the hour or half hour");	// Helps keep prices clean
    }

    private boolean onHalfHour(Instant t) {
        ZonedDateTime z = t.atZone(ZONE);
        
        return z.getMinute() % 30 == 0 && z.getSecond() == 0 && z.getNano() == 0;
    }

    private boolean isExclusionViolation(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause())
            if (t instanceof SQLException sql && "23P01".equals(sql.getSQLState())) return true;
        
        return false;
    }
}
