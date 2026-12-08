
package ca.yorku.group12.eecs4413.account;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import ca.yorku.group12.eecs4413.account.dto.LoginRequest;
import ca.yorku.group12.eecs4413.account.entity.Account;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.repository.AccountRepository;
import ca.yorku.group12.eecs4413.account.repository.PasswordResetRepository;
import ca.yorku.group12.eecs4413.account.service.AccountService;

class AccountServiceTests {

    private final AccountRepository accounts = mock(AccountRepository.class);
    private final PasswordResetRepository resets = mock(PasswordResetRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);

    private AccountService service;

    @BeforeEach
    void setUp() {
        service = new AccountService(accounts, resets, encoder);
    }

    private Account createCustomer(AccountStatus status) {
        return new Account(
                "Test",
                "Customer",
                "customer@example.com",
                encoder.encode("StrongPass1"),
                Role.CUSTOMER,
                status
        );
    }

    // -------- PROFILE TESTS --------

    @Test
    void customerCanUpdateTheirProfile() {
        Account customer = createCustomer(AccountStatus.ACTIVE);

        when(accounts.findByIdForUpdate(1001L))
                .thenReturn(Optional.of(customer));

        when(accounts.existsByEmail("updated@example.com"))
                .thenReturn(false);

        AccountService.ProfileUpdate update =
                new AccountService.ProfileUpdate(
                        "Updated",
                        "Customer",
                        "updated@example.com"
                );

        var response = service.updateMyProfile(1001L, update);

        assertEquals("Updated", response.getFirstName());
        assertEquals("Customer", response.getLastName());
        assertEquals("updated@example.com", response.getEmail());

        verify(accounts).flush();
    }

    @Test
    void profileUpdateRejectsDuplicateEmail() {
        Account customer = createCustomer(AccountStatus.ACTIVE);

        when(accounts.findByIdForUpdate(1001L))
                .thenReturn(Optional.of(customer));

        when(accounts.existsByEmail("taken@example.com"))
                .thenReturn(true);

        AccountService.ProfileUpdate update =
                new AccountService.ProfileUpdate(
                        "Updated",
                        "Customer",
                        "taken@example.com"
                );

        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> service.updateMyProfile(1001L, update)
        );

        assertEquals("customer@example.com", customer.getEmail());
        verify(accounts, never()).flush();
    }

    // -------- DEACTIVATION TESTS --------

    @Test
    void customerCanDeactivateTheirAccount() {
        Account customer = createCustomer(AccountStatus.ACTIVE);

        when(accounts.findByIdForUpdate(1001L))
                .thenReturn(Optional.of(customer));

        var response = service.deactivateAccount(1001L);

        assertEquals(AccountStatus.DEACTIVATED, response.getStatus());
    }

    @Test
    void administratorCannotBeDeactivatedThroughCustomerMethod() {
        Account admin = new Account(
                "System",
                "Administrator",
                "admin@example.com",
                encoder.encode("AdminPass1"),
                Role.ADMIN,
                AccountStatus.ACTIVE
        );

        when(accounts.findByIdForUpdate(1000L))
                .thenReturn(Optional.of(admin));

        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> service.deactivateAccount(1000L)
        );

        assertEquals(AccountStatus.ACTIVE, admin.getStatus());
    }

    // -------- ADMIN ACTIVATION TESTS --------

    @Test
    void administratorCanActivateDeactivatedCustomer() {
        Account customer = createCustomer(AccountStatus.DEACTIVATED);

        when(accounts.findByIdForUpdate(1001L))
                .thenReturn(Optional.of(customer));

        var response = service.activateAccount(1001L);

        assertEquals(AccountStatus.ACTIVE, response.getStatus());
    }

    // -------- REACTIVATION REQUEST TESTS --------

    @Test
    void customerCanRequestReactivationWithCorrectPassword() {
        Account customer = createCustomer(AccountStatus.DEACTIVATED);

        when(accounts.findByIdForUpdate(1001L))
                .thenReturn(Optional.of(customer));

        LoginRequest request = mock(LoginRequest.class);
        when(request.getAccountId()).thenReturn(1001L);
        when(request.getPassword()).thenReturn("StrongPass1");

        service.requestReactivation(request);

        assertEquals(
                AccountStatus.PENDING_ACTIVATION,
                customer.getStatus()
        );
    }

    @Test
    void reactivationRequestRejectsIncorrectPassword() {
        Account customer = createCustomer(AccountStatus.DEACTIVATED);

        when(accounts.findByIdForUpdate(1001L))
                .thenReturn(Optional.of(customer));

        LoginRequest request = mock(LoginRequest.class);
        when(request.getAccountId()).thenReturn(1001L);
        when(request.getPassword()).thenReturn("WrongPass1");

        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> service.requestReactivation(request)
        );

        assertEquals(AccountStatus.DEACTIVATED, customer.getStatus());
    }
}
