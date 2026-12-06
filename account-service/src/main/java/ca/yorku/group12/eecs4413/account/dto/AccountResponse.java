package ca.yorku.group12.eecs4413.account.dto;

import java.time.OffsetDateTime;

import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;

public class AccountResponse {

    private Long accountID;
    private String firstName;
    private String lastName;
    private String email;
    private Role role;
    private AccountStatus status;
    private OffsetDateTime createdAt;


    // Constructor
    public AccountResponse(Long accountID, String firstName,
            String lastName, String email, Role role,
            AccountStatus status, OffsetDateTime createdAt) {

        this.accountID = accountID;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.role = role;
        this.status = status;
        this.createdAt = createdAt;
    }

    // Getters
    public Long getAccountId() {
        return accountID;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getEmail() {
        return email;
    }

    public Role getRole() {
        return role;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}