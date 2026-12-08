
package ca.yorku.group12.eecs4413.account.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import ca.yorku.group12.eecs4413.account.dto.AccountResponse;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.service.AccountService;
import ca.yorku.group12.eecs4413.account.service.LoginTokenService;

class AdminAccountControllerTests {

    private AccountService accounts;
    private LoginTokenService tokens;
    private AdminAccountController controller;

    @BeforeEach
    void setUp() {
        accounts = mock(AccountService.class);
        tokens = mock(LoginTokenService.class);

        controller = new AdminAccountController(accounts, tokens);
    }

    @Test
    void listCustomersRequiresAdmin() {
        controller.listCustomers("Bearer admin-token");

        verify(tokens).requireActiveAccount("Bearer admin-token", Role.ADMIN);
        verify(accounts).getAllCustomers();
    }

    @Test
    void getCustomerRequiresAdmin() {
        controller.getCustomer("Bearer admin-token", 1001L);

        verify(tokens).requireActiveAccount("Bearer admin-token", Role.ADMIN);
        verify(accounts).getCustomerById(1001L);
    }

    @Test
    void editCustomerRequiresAdmin() {
        controller.editCustomer("Bearer admin-token", 1001L, null);

        verify(tokens).requireActiveAccount("Bearer admin-token", Role.ADMIN);
        verify(accounts).updateCustomerProfile(1001L, null);
    }

    @Test
    void activatesCustomerWhenStatusIsActive() {
        controller.changeStatus(
            "Bearer admin-token",
            1001L,
            new AdminAccountController.StatusUpdate(AccountStatus.ACTIVE)
        );

        verify(tokens).requireActiveAccount("Bearer admin-token", Role.ADMIN);
        verify(accounts).activateAccount(1001L);
        verify(accounts, never()).deactivateAccount(anyLong());
    }

    @Test
    void deactivatesCustomerWhenStatusIsDeactivated() {
        controller.changeStatus(
            "Bearer admin-token",
            1001L,
            new AdminAccountController.StatusUpdate(AccountStatus.DEACTIVATED)
        );

        verify(accounts).deactivateAccount(1001L);
        verify(accounts, never()).activateAccount(anyLong());
    }

    @Test
    void rejectsPendingActivationStatus() {
        assertThrows(IllegalArgumentException.class, () ->
            controller.changeStatus(
                "Bearer admin-token",
                1001L,
                new AdminAccountController.StatusUpdate(AccountStatus.PENDING_ACTIVATION)
            )
        );

        verify(accounts, never()).activateAccount(anyLong());
        verify(accounts, never()).deactivateAccount(anyLong());
    }

    @Test
    void rejectsMissingStatus() {
        assertThrows(IllegalArgumentException.class, () ->
            controller.changeStatus(
                "Bearer admin-token",
                1001L,
                new AdminAccountController.StatusUpdate(null)
            )
        );

        verify(accounts, never()).activateAccount(anyLong());
        verify(accounts, never()).deactivateAccount(anyLong());
    }

    @Test
    void doesNotAccessAccountsWhenAdminAuthenticationFails() {
        when(tokens.requireActiveAccount("Bearer customer-token", Role.ADMIN))
            .thenThrow(new ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN
            ));

        assertThrows(ResponseStatusException.class, () ->
            controller.listCustomers("Bearer customer-token")
        );

        verifyNoInteractions(accounts);
    }
}
