package ca.yorku.group12.eecs4413.account.dto;

public class ResetPasswordRequest {

    private final Long accountID;
    private final String code; 
    private final String newPassword; 
    
    public ResetPasswordRequest(Long accountID, String code, String newPassword) {
        this.accountID = accountID;
        this.code = code;
        this.newPassword = newPassword;
    }

    public Long getAccountId() {
        return accountID;
    }


    public String getCode() {
        return code;
    }


    public String getNewPassword() {
        return newPassword;
    }

}