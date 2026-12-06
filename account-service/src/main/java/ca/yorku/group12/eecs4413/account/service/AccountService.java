package ca.yorku.group12.eecs4413.account.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ca.yorku.group12.eecs4413.account.dto.AccountResponse;
import ca.yorku.group12.eecs4413.account.dto.LoginRequest;
import ca.yorku.group12.eecs4413.account.entity.Account;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.repository.AccountRepository;
import ca.yorku.group12.eecs4413.account.repository.PasswordResetRepository;

@Service
public class AccountService {
    private final AccountRepository accounts;
    private final PasswordResetRepository passwordResets;
    private final PasswordEncoder passwordEncoder;

    public AccountService(AccountRepository accounts, PasswordResetRepository passwordResets,
            PasswordEncoder passwordEncoder) {
        this.accounts = accounts;
        this.passwordResets = passwordResets;
        this.passwordEncoder = passwordEncoder;
    }

    public AccountResponse getMyAccount(long id) {
        return response(findAccount(id));
    }

    public List<AccountResponse> getAllCustomers() {
        return accounts.findAllByRole(Role.CUSTOMER).stream().map(AccountService::response).toList();
    }

    public AccountResponse getCustomerById(long id) {
        return response(requireCustomer(findAccount(id)));
    }

    @Transactional
    public AccountResponse updateMyProfile(long id, ProfileUpdate details) {
        return updateProfile(findForUpdate(id), details);
    }

    @Transactional
    public AccountResponse updateCustomerProfile(long id, ProfileUpdate details) {
        return updateProfile(requireCustomer(findForUpdate(id)), details);
    }

    private AccountResponse updateProfile(Account account, ProfileUpdate details) {
        String firstName = validateName(details.firstName());
        String lastName = validateName(details.lastName());
        String email = validateEmail(details.email());
        boolean emailChanged = !account.getEmail().equals(email);
        if (emailChanged && accounts.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This email is already registered.");
        }

        account.updateName(firstName, lastName);
        // Cancel unused reset codes when the registered email changes.
        if (emailChanged) {
            account.setEmail(email);
            passwordResets.findAllByAccountAndUsedFalse(account).forEach(reset -> reset.invalidate());
        }
        try {
            accounts.flush();
        } catch (DataIntegrityViolationException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This email is already registered.");
        }
        return response(account);
    }

    @Transactional
    public AccountResponse deactivateAccount(long id) {
        Account account = requireCustomer(findForUpdate(id));
        if (account.getStatus() != AccountStatus.DEACTIVATED) account.deactivate();
        return response(account);
    }

    @Transactional
    public AccountResponse activateAccount(long id) {
        Account account = requireCustomer(findForUpdate(id));
        if (account.getStatus() != AccountStatus.ACTIVE) account.activate();
        return response(account);
    }

    @Transactional
    public void requestReactivation(LoginRequest request) {
        if (request.getAccountId() == null || request.getAccountId() <= 0 || request.getPassword() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Check your Account ID and password.");
        }
        Account account = accounts.findByIdForUpdate(request.getAccountId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (!passwordEncoder.matches(request.getPassword(), account.getPasswordHash())
                || account.getRole() != Role.CUSTOMER) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Check your Account ID and password.");
        }
        if (account.getStatus() != AccountStatus.DEACTIVATED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    account.getStatus() == AccountStatus.PENDING_ACTIVATION
                            ? "Your activation request is already pending." : "This account is already active.");
        }
        // Keep the account inactive until an administrator approves it.
        account.pending();
    }

    private Account findAccount(long id) {
        return accounts.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Account findForUpdate(long id) {
        return accounts.findByIdForUpdate(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private static Account requireCustomer(Account account) {
        if (account.getRole() != Role.CUSTOMER) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return account;
    }

    static String validateName(String name) {
        if (name == null || name.isBlank() || name.strip().length() > 100) {
            throw new IllegalArgumentException("Enter a first and last name of up to 100 characters each.");
        }
        return name.strip();
    }

    static String validateEmail(String email) {
        if (email == null || email.strip().length() > 254 || !email.strip().matches("[^@\\s,;<>]+@[^@\\s,;<>]+")) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        return email.strip();
    }

    private static AccountResponse response(Account account) {
        return new AccountResponse(account.getAccountID(), account.getFirstName(), account.getLastName(),
                account.getEmail(), account.getRole(), account.getStatus(), account.getCreatedAt());
    }

    public record ProfileUpdate(String firstName, String lastName, String email) {}
}
