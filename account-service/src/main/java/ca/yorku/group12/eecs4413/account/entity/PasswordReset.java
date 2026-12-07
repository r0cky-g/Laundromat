package ca.yorku.group12.eecs4413.account.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "password_reset")
public class PasswordReset {

    private static final String RESET_TOKEN_PREFIX = "token:";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reset_id")
    private Long resetId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Column(name = "verification_code", nullable = false, length = 255)
    private String verificationCode;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "is_used", nullable = false)
    private boolean used = false;

    @Column(name = "attempts", nullable = false)
    private int attempts = 0;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected PasswordReset() {
        // Required by JPA
    }

    public PasswordReset(Account account, String verificationCode,
                         OffsetDateTime expiresAt) {
        this.account = account;
        this.verificationCode = verificationCode;
        this.expiresAt = expiresAt;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = OffsetDateTime.now();
    }

    public Long getResetId() {
        return resetId;
    }

    public Account getAccount() {
        return account;
    }

    public String getVerificationCode() {
        return verificationCode;
    }

    public boolean hasResetToken() {
        return verificationCode.startsWith(RESET_TOKEN_PREFIX);
    }

    public void replaceCodeWithResetToken(String tokenHash) {
        this.verificationCode = RESET_TOKEN_PREFIX + tokenHash;
    }

    public String getResetTokenHash() {
        return verificationCode.substring(RESET_TOKEN_PREFIX.length());
    }

    public OffsetDateTime getExpiresAt() {
        return expiresAt;
    }

    public boolean isUsed() {
        return used;
    }

    public int getAttempts() {
        return attempts;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    // Password-reset operations
    public void markAsUsed() {
        this.used = true;
    }

    public void invalidate() {
        this.used = true;
    }

    public void incrementAttempts() {
        this.attempts++;
    }
}
