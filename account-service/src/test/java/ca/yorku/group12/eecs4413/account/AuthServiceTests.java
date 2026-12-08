
package ca.yorku.group12.eecs4413.account;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import ca.yorku.group12.eecs4413.account.client.AccountNotificationClient;
import ca.yorku.group12.eecs4413.account.dto.LoginRequest;
import ca.yorku.group12.eecs4413.account.dto.RegisterRequest;
import ca.yorku.group12.eecs4413.account.entity.Account;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.repository.AccountRepository;
import ca.yorku.group12.eecs4413.account.repository.PasswordResetRepository;
import ca.yorku.group12.eecs4413.account.service.AuthService;

class AuthServiceTests {

    private final AccountRepository accounts = mock(AccountRepository.class);
    private final PasswordResetRepository resets = mock(PasswordResetRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final AccountNotificationClient notifications =
            mock(AccountNotificationClient.class);
    private final ApplicationEventPublisher events =
            mock(ApplicationEventPublisher.class);

    private AuthService auth;

    @BeforeEach
    void setUp() {
        auth = new AuthService(accounts, resets, encoder, notifications, events);
    }

    // ---------------- REGISTRATION TESTS ----------------

    @Test
    void registerCustomerSuccessfully() {
        RegisterRequest request = mock(RegisterRequest.class);

        when(request.getFirstName()).thenReturn("Test");
        when(request.getLastName()).thenReturn("Customer");
        when(request.getEmail()).thenReturn("test@example.com");
        when(request.getPassword()).thenReturn("StrongPass1");

        when(accounts.existsByEmail("test@example.com")).thenReturn(false);

        Account savedAccount = mock(Account.class);
        when(savedAccount.getAccountID()).thenReturn(1001L);
        when(savedAccount.getFirstName()).thenReturn("Test");
        when(savedAccount.getLastName()).thenReturn("Customer");
        when(savedAccount.getEmail()).thenReturn("test@example.com");
        when(savedAccount.getRole()).thenReturn(Role.CUSTOMER);
        when(savedAccount.getStatus()).thenReturn(AccountStatus.ACTIVE);

        when(accounts.save(any(Account.class))).thenReturn(savedAccount);

        var response = auth.registerCustomer(request);

        assertEquals(1001L, response.getAccountId());
        assertEquals(Role.CUSTOMER, response.getRole());
        assertEquals(AccountStatus.ACTIVE, response.getStatus());

        verify(accounts).save(any(Account.class));
        verify(events).publishEvent(any(AuthService.CustomerRegistered.class));
    }

    @Test
    void registrationRejectsDuplicateEmail() {
        RegisterRequest request = mock(RegisterRequest.class);

        when(request.getFirstName()).thenReturn("Test");
        when(request.getLastName()).thenReturn("Customer");
        when(request.getEmail()).thenReturn("existing@example.com");
        when(request.getPassword()).thenReturn("StrongPass1");

        when(accounts.existsByEmail("existing@example.com")).thenReturn(true);

        assertThrows(
                AuthService.EmailAlreadyRegisteredException.class,
                () -> auth.registerCustomer(request)
        );

        verify(accounts, never()).save(any(Account.class));
        verify(events, never()).publishEvent(any());
    }

    @Test
    void registrationRejectsWeakPassword() {
        RegisterRequest request = mock(RegisterRequest.class);

        when(request.getPassword()).thenReturn("weak");

        assertThrows(
                IllegalArgumentException.class,
                () -> auth.registerCustomer(request)
        );

        verify(accounts, never()).save(any(Account.class));
    }

    
@Test
void registrationStoresHashedPassword() {
    RegisterRequest request = mock(RegisterRequest.class);

    when(request.getFirstName()).thenReturn("Test");
    when(request.getLastName()).thenReturn("Customer");
    when(request.getEmail()).thenReturn("test@example.com");
    when(request.getPassword()).thenReturn("StrongPass1");

    when(accounts.existsByEmail("test@example.com")).thenReturn(false);

    when(accounts.save(any(Account.class)))
            .thenAnswer(invocation -> {
                Account account = invocation.getArgument(0);

                assertNotEquals("StrongPass1", account.getPasswordHash());
                assertTrue(encoder.matches(
                        "StrongPass1",
                        account.getPasswordHash()
                ));

                Account saved = mock(Account.class);
                when(saved.getAccountID()).thenReturn(1001L);
                when(saved.getFirstName()).thenReturn(account.getFirstName());
                when(saved.getLastName()).thenReturn(account.getLastName());
                when(saved.getEmail()).thenReturn(account.getEmail());
                when(saved.getRole()).thenReturn(account.getRole());
                when(saved.getStatus()).thenReturn(account.getStatus());

                return saved;
            });

        auth.registerCustomer(request);
        verify(accounts).save(any(Account.class));
    }


    // ---------------- LOGIN TESTS ----------------

    @Test
    void loginSuccessfullyWithCorrectCredentials() {
        Account customer = new Account(
                "Test",
                "Customer",
                "test@example.com",
                encoder.encode("StrongPass1"),
                Role.CUSTOMER,
                AccountStatus.ACTIVE
        );

        LoginRequest request = mock(LoginRequest.class);
        when(request.getAccountId()).thenReturn(1001L);
        when(request.getPassword()).thenReturn("StrongPass1");

        when(accounts.findById(1001L)).thenReturn(Optional.of(customer));

        var response = auth.login(request);

        assertEquals(Role.CUSTOMER, response.getRole());
        assertEquals(AccountStatus.ACTIVE, response.getStatus());
    }

    @Test
    void loginRejectsIncorrectPassword() {
        Account customer = new Account(
                "Test",
                "Customer",
                "test@example.com",
                encoder.encode("StrongPass1"),
                Role.CUSTOMER,
                AccountStatus.ACTIVE
        );

        LoginRequest request = mock(LoginRequest.class);
        when(request.getAccountId()).thenReturn(1001L);
        when(request.getPassword()).thenReturn("WrongPass1");

        when(accounts.findById(1001L)).thenReturn(Optional.of(customer));

        assertThrows(
                IllegalArgumentException.class,
                () -> auth.login(request)
        );
    }

    @Test
    void loginRejectsNonexistentAccount() {
        LoginRequest request = mock(LoginRequest.class);
        when(request.getAccountId()).thenReturn(9999L);
        when(request.getPassword()).thenReturn("StrongPass1");

        when(accounts.findById(9999L)).thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> auth.login(request)
        );
    }

    @Test
    void loginRejectsDeactivatedAccount() {
        Account customer = new Account(
                "Test",
                "Customer",
                "test@example.com",
                encoder.encode("StrongPass1"),
                Role.CUSTOMER,
                AccountStatus.DEACTIVATED
        );

        LoginRequest request = mock(LoginRequest.class);
        when(request.getAccountId()).thenReturn(1001L);
        when(request.getPassword()).thenReturn("StrongPass1");

        when(accounts.findById(1001L)).thenReturn(Optional.of(customer));

        assertThrows(
                AuthService.InactiveAccountException.class,
                () -> auth.login(request)
        );
    }

    @Test
    void loginRejectsPendingActivationAccount() {
        Account customer = new Account(
                "Test",
                "Customer",
                "test@example.com",
                encoder.encode("StrongPass1"),
                Role.CUSTOMER,
                AccountStatus.PENDING_ACTIVATION
        );

        LoginRequest request = mock(LoginRequest.class);
        when(request.getAccountId()).thenReturn(1001L);
        when(request.getPassword()).thenReturn("StrongPass1");
        when(accounts.findById(1001L)).thenReturn(Optional.of(customer));
        assertThrows(
                AuthService.InactiveAccountException.class,
                () -> auth.login(request)
        );
    }
}
