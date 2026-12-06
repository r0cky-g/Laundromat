package ca.yorku.group12.eecs4413.account.repository;


import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ca.yorku.group12.eecs4413.account.entity.Account;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import java.util.Optional;
import java.util.List;


public interface AccountRepository extends JpaRepository<Account, Long>{
    
    // Lock the account while its profile, status, or reset code is being changed.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.accountID = :id")
    Optional<Account> findByIdForUpdate(@Param("id") Long accountId);

    Optional<Account> findByEmail(String email);

    // List<Account> findByAccountID(Long accountID);
    //Account findByEmail( String email);

    boolean existsByEmail(String email);

    //Account save(Account account);

    List<Account> findAllByRole( Role role);
    List<Account> findAllByRoleAndStatus( Role role, AccountStatus status);
}