package ca.yorku.group12.eecs4413.account.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import ca.yorku.group12.eecs4413.account.entity.Account;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import java.util.Optional;
import java.util.List;


public interface AccountRepository extends JpaRepository<Account, Long>{
    
    Optional<Account> findByEmail(String email);

    // List<Account> findByAccountID(Long accountID);
    //Account findByEmail( String email);

    boolean existsByEmail(String email);

    //Account save(Account account);

    List<Account> findAllByRole( Role role);
    List<Account> findAllByRoleAndStatus( Role role, AccountStatus status);
}