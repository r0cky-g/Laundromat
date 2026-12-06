package ca.yorku.group12.eecs4413.account.service;

import ca.yorku.group12.eecs4413.account.repository.AccountRepository; 
import ca.yorku.group12.eecs4413.account.dto.AccountResponse;
import ca.yorku.group12.eecs4413.account.dto.UpdateEmailRequest;
import ca.yorku.group12.eecs4413.account.entity.Account;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import ca.yorku.group12.eecs4413.account.entity.Role;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class AccountService{

    private final AccountRepository accountRepository;

     public AccountService(AccountRepository accountRepository){
        this.accountRepository = accountRepository;
    }

    public AccountResponse getMyAccount(Long accountId) {

    // Find the account using its ID
    Account account = accountRepository.findById(accountId)
        .orElseThrow(() -> new IllegalArgumentException(
            "Account not found."
        ));

    // Return account information
    return new AccountResponse(
        account.getAccountID(),
        account.getFirstName(),
        account.getLastName(),
        account.getEmail(),
        account.getRole(),
        account.getStatus(),
        account.getCreatedAt()
    );
    }

    public AccountResponse updateMyEmail(Long accountId, UpdateEmailRequest request) {

    // Find the account using its ID
    Account account = accountRepository.findById(accountId)
        .orElseThrow(() -> new IllegalArgumentException(
            "Account not found."
        ));

    // Check whether the new email is already in use
    if (!account.getEmail().equalsIgnoreCase(request.getEmail())
        && accountRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException(
             "This email address is already in use."
    );
    }

    // Update the account's email
        account.setEmail(request.getEmail());
    

    // Save the updated account
    Account updatedAccount = accountRepository.save(account);

    // Return updated account information
    return new AccountResponse(
        updatedAccount.getAccountID(),
        updatedAccount.getFirstName(),
        updatedAccount.getLastName(),
        updatedAccount.getEmail(),
        updatedAccount.getRole(),
        updatedAccount.getStatus(),
        updatedAccount.getCreatedAt()
    );
    }

    public AccountResponse deactivateAccount(Long accountId) {

    // Find the account using its ID
    Account account = accountRepository.findById(accountId)
        .orElseThrow(() -> new IllegalArgumentException(
            "Account not found."
        ));

    if (account.getRole() != Role.CUSTOMER) {
    throw new IllegalArgumentException(
        "Only customer accounts can have their status changed."
    );
    }
    if (account.getStatus() != AccountStatus.ACTIVE) {
    throw new IllegalArgumentException(
        "Only active accounts can be deactivated."
    );
}

    // Deactivate the account
    account.deactivate();
    // Save the updated account
    Account updatedAccount = accountRepository.save(account);

    // Return updated account information
    return new AccountResponse(
        updatedAccount.getAccountID(),
        updatedAccount.getFirstName(),
        updatedAccount.getLastName(),
        updatedAccount.getEmail(),
        updatedAccount.getRole(),
        updatedAccount.getStatus(),
        updatedAccount.getCreatedAt()
    );
    }

    public AccountResponse activateAccount(Long accountId) {

    // Find the account using its ID
    Account account = accountRepository.findById(accountId)
        .orElseThrow(() -> new IllegalArgumentException(
            "Account not found."
        ));

    if (account.getRole() != Role.CUSTOMER) {
    throw new IllegalArgumentException(
        "Only customer accounts can have their status changed."
    );
    }

    // Activate the account
    if (account.getStatus() == AccountStatus.ACTIVE) {
        throw new IllegalArgumentException(
            "Account is already active."
        );
    }

    account.activate();
    // Save the updated account
    Account updatedAccount = accountRepository.save(account);

    // Return updated account information
    return new AccountResponse(
        updatedAccount.getAccountID(),
        updatedAccount.getFirstName(),
        updatedAccount.getLastName(),
        updatedAccount.getEmail(),
        updatedAccount.getRole(),
        updatedAccount.getStatus(),
        updatedAccount.getCreatedAt()
    );
    
    }

    public AccountResponse requestReactivation(Long accountId) {

    // Find the account using its ID
    Account account = accountRepository.findById(accountId)
        .orElseThrow(() -> new IllegalArgumentException(
            "Account not found."
        ));

    if (account.getRole() != Role.CUSTOMER) {
    throw new IllegalArgumentException(
        "Only customer accounts can have their status changed."
    );
    }

    // Request reactivation for the account
    if (account.getStatus() != AccountStatus.DEACTIVATED) {
    throw new IllegalArgumentException(
        "Only deactivated accounts can request reactivation."
    );
}

    account.pending();
    // Save the updated account
    Account updatedAccount = accountRepository.save(account);

    // Return updated account information
    return new AccountResponse(
        updatedAccount.getAccountID(),
        updatedAccount.getFirstName(),
        updatedAccount.getLastName(),
        updatedAccount.getEmail(),
        updatedAccount.getRole(),
        updatedAccount.getStatus(),
        updatedAccount.getCreatedAt()
    );
    
    }


    public List<AccountResponse> getAllCustomers() {
    // Retrieve all customer accounts
    List<Account> customers = accountRepository.findAllByRole(Role.CUSTOMER);

    // Convert each Account entity into an AccountResponse
    return customers.stream()
        .map(account -> new AccountResponse(
            account.getAccountID(),
            account.getFirstName(),
            account.getLastName(),
            account.getEmail(),
            account.getRole(),
            account.getStatus(),
            account.getCreatedAt()
        ))
        .toList();
}
    
    public AccountResponse getCustomerById(Long accountId) {

        // Find the account using its ID
    Account account = accountRepository.findById(accountId)
        .orElseThrow(() -> new IllegalArgumentException(
            "Account not found."
        ));

     // Make sure the account is a customer, not the built-in admin
    if (account.getRole() != Role.CUSTOMER) {
        throw new IllegalArgumentException(
            "Customer account not found."
        );
    }

    return new AccountResponse(
        account.getAccountID(),
        account.getFirstName(),
        account.getLastName(),
        account.getEmail(),
        account.getRole(),
        account.getStatus(),
        account.getCreatedAt()
    );
    }
}

