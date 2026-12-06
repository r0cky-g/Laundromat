package ca.yorku.group12.eecs4413.account.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import ca.yorku.group12.eecs4413.account.entity.Account;
import ca.yorku.group12.eecs4413.account.entity.PasswordReset;

import java.util.Optional;
import java.util.List;

public interface PasswordResetRepository extends JpaRepository<PasswordReset, Long> {
    
    // retrieves the newest unused password-reset request for a particular account.
    Optional<PasswordReset> findTopByAccountAndUsedFalseOrderByCreatedAtDesc(Account account);
    
    // To invalidate previous unused codes so that only the newest one can be used.
    List<PasswordReset> findAllByAccountAndUsedFalse(Account account);
}