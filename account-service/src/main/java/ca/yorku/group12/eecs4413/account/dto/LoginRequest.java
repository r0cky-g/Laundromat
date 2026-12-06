package ca.yorku.group12.eecs4413.account.dto;

public class LoginRequest{

    private Long accountID;
    private String password; 

    // Getters
    public Long getAccountId() {
        return accountID;
    }

    public String getPassword() {
        return password;
    }

    // Setters
    public void setAccountId(Long accountID) {
        this.accountID = accountID;
    }

    public void setPassword(String password) {
        this.password = password;
    }


}