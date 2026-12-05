package ca.yorku.group12.eecs4413.machine.model;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.time.Instant;

@Repository
public interface MachineRepository extends JpaRepository<Machine, Integer> {

    List<Machine> findByStatus(MachineStatus status);

    List<Machine> findByStatusIn(Collection<MachineStatus> statuses);

    List<Machine> findByMachineType(MachineType machineType);

    List<Machine> findByStatusAndCycleEndsAtLessThanEqual(
            MachineStatus status,
            Instant time);

@Modifying
@Transactional
@Query("""
        UPDATE Machine m
        SET m.status = :newStatus,
        m.cycleEndsAt = :cycleEndsAt
        WHERE m.machineId = :machineId
        AND m.status = :expectedStatus
        """)
int startCycleIfReserved(
        @Param("machineId") int machineId,
        @Param("expectedStatus") MachineStatus expectedStatus,
        @Param("newStatus") MachineStatus newStatus,
        @Param("cycleEndsAt") Instant cycleEndsAt);



@Modifying
@Transactional
@Query("""
        UPDATE Machine m
        SET m.status = ca.yorku.group12.eecs4413.machine.model.MachineStatus.AVAIL,
                m.cycleEndsAt = null
        WHERE m.machineId = :machineId
        AND m.status = ca.yorku.group12.eecs4413.machine.model.MachineStatus.IN_USE
        """)
int completeCycleIfInUse(@Param("machineId") int machineId);
        


@Modifying
@Transactional
@Query("""
        UPDATE Machine m
        SET m.status = :newStatus,
            m.cycleEndsAt = null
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