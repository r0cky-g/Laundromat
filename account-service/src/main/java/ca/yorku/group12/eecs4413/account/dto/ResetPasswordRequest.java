package ca.yorku.group12.eecs4413.account.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

public class ResetPasswordRequest {

    private final Long accountID;
    private final String code;
    private final String resetToken;
    private final String newPassword;

    // Read the account ID, code, and new password from the reset form.
    @JsonCreator
    public ResetPasswordRequest(@JsonProperty("accountId") Long accountID,
            @JsonProperty("code") String code, @JsonProperty("resetToken") String resetToken,
            @JsonProperty("newPassword") String newPassword) {
        this.accountID = accountID;
        this.code = code;
        this.resetToken = resetToken;
        this.newPassword = newPassword;
    }

    public Long getAccountId() {
        return accountID;
    }


    public String getCode() {
        return code;
    }


    public String getResetToken() {
        return resetToken;
    }

    public String getNewPassword() {
        return newPassword;
    }

}
