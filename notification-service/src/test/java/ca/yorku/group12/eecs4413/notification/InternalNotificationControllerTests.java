package ca.yorku.group12.eecs4413.notification;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import ca.yorku.group12.eecs4413.notification.client.AccountContactClient;
import ca.yorku.group12.eecs4413.notification.controller.InternalNotificationController;
import ca.yorku.group12.eecs4413.notification.service.NotificationService;

class InternalNotificationControllerTests {

    private static final String PATH = "/internal/notifications/cycle-completed";
    private static final String RESET_PATH = "/internal/notifications/password-reset";
    private static final String SIGNUP_PATH = "/internal/notifications/account-registered";
    private static final String SIGNUP_REQUEST = """
            {"accountId":123,"email":"customer@example.invalid"}
            """;
    private static final String RESET_REQUEST = """
            {"accountId":"C1001","email":"customer@example.invalid","verificationCode":"012345"}
            """;
    private static final String NOTICE = """
            {"accountId":"C1001","email":"customer@example.invalid","machineId":3}
            """;

    private final NotificationService service = mock(NotificationService.class);
    private final InternalNotificationController controller = new InternalNotificationController(
            service, mock(AccountContactClient.class), "test-key", "account-test-key");
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).build();

    @Test
    void acceptsMachineServicePayload() throws Exception {
        mvc.perform(post(PATH).header("X-Internal-Key", "test-key")
                .contentType(MediaType.APPLICATION_JSON).content(NOTICE))
                .andExpect(status().isNoContent());

        verify(service).sendCycleCompletion("C1001", "customer@example.invalid", 3);
    }

    @Test
    void rejectsMissingAndIncorrectKeys() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(NOTICE))
                .andExpect(status().isForbidden());
        mvc.perform(post(PATH).header("X-Internal-Key", "wrong-key")
                .contentType(MediaType.APPLICATION_JSON).content(NOTICE))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void rejectsInvalidMachineId() throws Exception {
        mvc.perform(post(PATH).header("X-Internal-Key", "test-key")
                .contentType(MediaType.APPLICATION_JSON).content(NOTICE.replace("3}", "0}")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void sendsPasswordResetEmailAndReturnsOnlyDeliveryResult() throws Exception {
        when(service.sendPasswordResetCode("C1001", "customer@example.invalid", "012345")).thenReturn(42L);

        mvc.perform(post(RESET_PATH).header("X-Internal-Key", "account-test-key")
                .contentType(MediaType.APPLICATION_JSON).content(RESET_REQUEST))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationId").value(42))
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.verificationCode").doesNotExist());

        verify(service).sendPasswordResetCode("C1001", "customer@example.invalid", "012345");
    }

    // Only Account Service can request a password reset email.
    @Test
    void rejectsMissingOrMachineKeyForPasswordReset() throws Exception {
        mvc.perform(post(RESET_PATH).contentType(MediaType.APPLICATION_JSON).content(RESET_REQUEST))
                .andExpect(status().isForbidden());
        mvc.perform(post(RESET_PATH).header("X-Internal-Key", "test-key")
                .contentType(MediaType.APPLICATION_JSON).content(RESET_REQUEST))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void sendsWelcomeEmailForAValidAccount() throws Exception {
        mvc.perform(post(SIGNUP_PATH).header("X-Internal-Key", "account-test-key")
                .contentType(MediaType.APPLICATION_JSON).content(SIGNUP_REQUEST))
                .andExpect(status().isNoContent());

        verify(service).sendRegistrationEmail("123", "customer@example.invalid");
    }

    @Test
    void rejectsUnauthorizedOrInvalidWelcomeEmailRequests() throws Exception {
        mvc.perform(post(SIGNUP_PATH).header("X-Internal-Key", "test-key")
                .contentType(MediaType.APPLICATION_JSON).content(SIGNUP_REQUEST))
                .andExpect(status().isForbidden());
        mvc.perform(post(SIGNUP_PATH).header("X-Internal-Key", "account-test-key")
                .contentType(MediaType.APPLICATION_JSON).content(SIGNUP_REQUEST.replace("123", "0")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void rejectsInvalidPasswordResetCode() throws Exception {
        mvc.perform(post(RESET_PATH).header("X-Internal-Key", "account-test-key")
                .contentType(MediaType.APPLICATION_JSON).content(RESET_REQUEST.replace("012345", "12345")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }
}
