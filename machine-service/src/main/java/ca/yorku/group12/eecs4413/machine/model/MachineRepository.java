package ca.yorku.group12.eecs4413.machine.model;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

@Repository
public interface MachineRepository extends JpaRepository<Machine, Integer> {

	List<Machine> findByStatus(MachineStatus status);

	List<Machine> findByStatusIn(Collection<MachineStatus> statuses);

	List<Machine> findByMachineType(MachineType machineType);

	@Modifying
	@Transactional
	@Query("""
			UPDATE Machine m
			SET m.status = :status
			WHERE m.machineId = :machineId
			""")
	int updateStatus(
			@Param("machineId") int machineId,
			@Param("status") MachineStatus status);
}
