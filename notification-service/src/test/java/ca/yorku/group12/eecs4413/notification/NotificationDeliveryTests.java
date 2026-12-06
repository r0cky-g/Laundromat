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

import java.time.OffsetDateTime;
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

import ca.yorku.group12.eecs4413.notification.repository.NotificationRepository;
import ca.yorku.group12.eecs4413.notification.service.NotificationService;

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
