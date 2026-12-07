package ca.yorku.group12.eecs4413.machine.model;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.time.Instant;

@Repository
public interface MachineRepository extends JpaRepository<Machine, Integer> {

    List<Machine> findByStatus(MachineStatus status);

    List<Machine> findByStatusIn(Collection<MachineStatus> statuses);

    List<Machine> findByMachineType(MachineType machineType);

    @Modifying
    @Transactional
    @Query("UPDATE Machine m SET m.capacity = :capacity, m.location = :location WHERE m.machineId = :machineId")
    int updateDetails(@Param("machineId") int machineId,
            @Param("capacity") BigDecimal capacity, @Param("location") String location);

    @Query("""
            SELECT m.machineId FROM Machine m
            WHERE m.status = :status AND m.cycleEndsAt <= :cutoff
            ORDER BY m.machineId
            """)
    List<Integer> findExpiredCycleIds(@Param("status") MachineStatus status, @Param("cutoff") Instant cutoff);

@Modifying
@Transactional
@Query("""
        UPDATE Machine m
        SET m.status = :newStatus,
        m.cycleEndsAt = :cycleEndsAt,
        m.cycleAccountId = :accountId
        WHERE m.machineId = :machineId
        AND m.status IN (
            ca.yorku.group12.eecs4413.machine.model.MachineStatus.AVAIL,
            ca.yorku.group12.eecs4413.machine.model.MachineStatus.RES
        )
        """)
int startCycleIfIdle(
        @Param("machineId") int machineId,
        @Param("newStatus") MachineStatus newStatus,
        @Param("cycleEndsAt") Instant cycleEndsAt,
        @Param("accountId") String accountId);



    // Lock the machine while the cycle is being completed.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Machine m WHERE m.machineId = :machineId")
    Optional<Machine> findForCycleCompletion(@Param("machineId") int machineId);

@Modifying
@Transactional
@Query("""
        UPDATE Machine m
        SET m.status = :newStatus,
            m.cycleEndsAt = null,
            m.cycleAccountId = null
        WHERE m.machineId = :machineId
        AND m.status = :expectedStatus
        """)
int updateStatusIfCurrent(
        @Param("machineId") int machineId,
        @Param("expectedStatus") MachineStatus expectedStatus,
        @Param("newStatus") MachineStatus newStatus);



@Modifying
@Transactional
@Query("""
        DELETE FROM Machine m
        WHERE m.machineId = :machineId
        AND m.status NOT IN (
            ca.yorku.group12.eecs4413.machine.model.MachineStatus.RES,
            ca.yorku.group12.eecs4413.machine.model.MachineStatus.IN_USE
        )
        """)
int deleteIfNotActive(
        @Param("machineId") int machineId);

}