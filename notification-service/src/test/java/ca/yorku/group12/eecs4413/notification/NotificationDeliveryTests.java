package ca.yorku.group12.eecs4413.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Date;
import java.util.UUID;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import ca.yorku.group12.eecs4413.notification.controller.NotificationController;
import ca.yorku.group12.eecs4413.notification.repository.NotificationRepository;
import ca.yorku.group12.eecs4413.notification.service.NotificationService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

class NotificationDeliveryTests {

    private NotificationRepository repository;
    private NotificationService service;
    private JavaMailSender sender;

    @BeforeEach
    void setUp() {
        var dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        new ResourceDatabasePopulator(new ClassPathResource("db/migration/V1__create_notifications.sql"))
                .execute(dataSource);
        repository = new NotificationRepository(dataSource);

        sender = mock(JavaMailSender.class);
        var beans = new DefaultListableBeanFactory();
        beans.registerSingleton("mailSender", sender);
        service = new NotificationService(repository, beans.getBeanProvider(JavaMailSender.class),
                "sender@example.invalid");
    }

    @Test
    void recordsFailedEmailWithoutASentTime() throws Exception {
        doThrow(new MailSendException("Simulated delivery failure"))
                .when(sender).send(any(SimpleMailMessage.class));
        var start = OffsetDateTime.parse("2026-11-29T14:00:00-05:00");

        assertThrows(MailSendException.class, () -> service.sendReservationConfirmation(
                "C1001", "customer@example.invalid", 42, start, start.plusHours(1)));

        var records = repository.findByAccountId("C1001");
        assertEquals(1, records.size());
        assertEquals("FAILED", records.getFirst().status());
        assertNull(records.getFirst().sentAt());
    }

    @Test
    void sendsAccountIdToRegisteredEmailAndShowsItInHistory() throws Exception {
        long id = service.sendRegistrationEmail("123", "customer@example.invalid");

        var message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(message.capture());
        assertEquals("customer@example.invalid", message.getValue().getTo()[0]);
        assertEquals("Welcome to Absolute Laundry", message.getValue().getSubject());
        assertTrue(message.getValue().getText().contains("Your Account ID is 123."));

        var record = repository.findByIdAndAccountId(id, "123").orElseThrow();
        assertEquals("ACCOUNT_REGISTERED", record.type());
        assertEquals("SENT", record.status());
        assertEquals(message.getValue().getText(), service.getDetail(id, "123").orElseThrow().message());
        assertTrue(service.getDetail(id, "456").isEmpty());
    }

    @Test
    void protectsNotificationHistoryAndDetailsByAccount() throws Exception {
        long firstId = service.sendRegistrationEmail("101", "first@example.invalid");
        long secondId = service.sendRegistrationEmail("202", "second@example.invalid");
        String secret = "notification-history-test-signing-key";
        var key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .subject("101")
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(key)
                .compact();
        String authorization = "Bearer " + token;
        var mvc = MockMvcBuilders.standaloneSetup(new NotificationController(service, secret)).build();

        mvc.perform(get("/api/notifications"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/notifications/{notificationId}", firstId))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/notifications").header("Authorization", authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].notificationId").value((int) firstId));
        mvc.perform(get("/api/notifications/{notificationId}", firstId)
                .header("Authorization", authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationId").value((int) firstId))
                .andExpect(jsonPath("$.status").value("SENT"));
        mvc.perform(get("/api/notifications/{notificationId}", secondId)
                .header("Authorization", authorization))
                .andExpect(status().isNotFound());
    }

    // Check the email body and saved history separately.
    @Test
    void sendsResetCodeButKeepsItOutOfStoredHistory() throws Exception {
        long id = service.sendPasswordResetCode("C1001", "customer@example.invalid", "012345");

        var message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(message.capture());
        assertTrue(message.getValue().getText().contains("012345"));

        var record = repository.findByIdAndAccountId(id, "C1001").orElseThrow();
        assertEquals("SENT", record.status());
        assertNotNull(record.sentAt());
        assertNull(record.message());
        assertNull(service.getDetail(id, "C1001").orElseThrow().message());
        assertTrue(service.getDetail(id, "C1002").isEmpty());
    }
}
