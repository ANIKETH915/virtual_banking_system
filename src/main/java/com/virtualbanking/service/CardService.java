package com.virtualbanking.service;

import com.virtualbanking.dto.CardControlsRequest;
import com.virtualbanking.dto.CardDetailsResponse;
import com.virtualbanking.dto.CardPaymentRequest;
import com.virtualbanking.dto.CardResponse;
import com.virtualbanking.dto.TransactionResponse;
import com.virtualbanking.entity.Account;
import com.virtualbanking.entity.Card;
import com.virtualbanking.entity.Transaction;
import com.virtualbanking.entity.TransactionType;
import com.virtualbanking.entity.User;
import com.virtualbanking.exception.InsufficientBalanceException;
import com.virtualbanking.exception.InvalidTransactionException;
import com.virtualbanking.exception.ResourceNotFoundException;
import com.virtualbanking.repository.AccountRepository;
import com.virtualbanking.repository.CardRepository;
import com.virtualbanking.repository.TransactionRepository;
import com.virtualbanking.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Random;
import java.util.UUID;

@Service
public class CardService {

    public static final String CARD_FROZEN_MESSAGE = "Card is frozen. Transactions are not permitted.";

    private final CardRepository cardRepository;
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final TransactionPinService transactionPinService;
    private final TransactionRepository transactionRepository;
    private final NotificationService notificationService;

    public CardService(CardRepository cardRepository,
                       UserRepository userRepository,
                       AccountRepository accountRepository,
                       TransactionPinService transactionPinService,
                       TransactionRepository transactionRepository,
                       NotificationService notificationService) {
        this.cardRepository = cardRepository;
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.transactionPinService = transactionPinService;
        this.transactionRepository = transactionRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public Card getOrCreateCard(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        Account account = user.getAccount();
        if (account == null) {
            throw new ResourceNotFoundException("Account not found for user: " + username);
        }

        return cardRepository.findByAccount(account).orElseGet(() -> {
            Card newCard = new Card();
            newCard.setAccount(account);
            newCard.setCardHolderName(user.getUsername().toUpperCase());

            // Simulation PAN only — 0000 prefix is intentionally not a payment-network BIN.
            String accNum = account.getAccountNumber();
            String last4 = accNum.length() >= 4 ? accNum.substring(accNum.length() - 4) : "0000";
            newCard.setCardNumber("0000 0000 0000 " + last4);
            newCard.setExpiryDate("12/29");
            newCard.setCvv(String.format("%03d", new Random().nextInt(900) + 100));
            newCard.setIsFrozen(false);
            newCard.setOnlinePayments(true);
            newCard.setContactless(true);
            newCard.setInternational(false);
            newCard.setAtmWithdrawals(true);
            newCard.setDailyLimit(new BigDecimal("50000.00"));
            newCard.setMonthlyLimit(new BigDecimal("200000.00"));
            return cardRepository.save(newCard);
        });
    }

    @Transactional
    public CardResponse getCardResponse(String username) {
        Card card = getOrCreateCard(username);
        Boolean dbFrozen = cardRepository.readIsFrozenById(card.getId());
        if (dbFrozen != null) {
            card.setIsFrozen(dbFrozen);
        }
        return mapToResponse(card);
    }

    @Transactional
    public CardResponse toggleFreeze(String username) {
        Card card = getOrCreateCard(username);
        boolean currentlyFrozen = isCardFrozenInDatabase(card);
        boolean nextFrozen = !currentlyFrozen;
        int updated = cardRepository.updateIsFrozenById(card.getId(), nextFrozen);
        if (updated != 1) {
            throw new InvalidTransactionException("Unable to update card freeze status.");
        }
        card.setIsFrozen(nextFrozen);
        return mapToResponse(card);
    }

    @Transactional
    public CardResponse updateControls(String username, CardControlsRequest req) {
        Card card = getOrCreateCard(username);
        validateCardAndAccount(card);
        if (req.getOnlinePayments() != null) card.setOnlinePayments(req.getOnlinePayments());
        if (req.getContactless() != null) card.setContactless(req.getContactless());
        if (req.getInternational() != null) card.setInternational(req.getInternational());
        if (req.getAtmWithdrawals() != null) card.setAtmWithdrawals(req.getAtmWithdrawals());
        if (req.getDailyLimit() != null) card.setDailyLimit(req.getDailyLimit());
        if (req.getMonthlyLimit() != null) card.setMonthlyLimit(req.getMonthlyLimit());

        Card saved = cardRepository.save(card);
        return mapToResponse(saved);
    }

    @Transactional
    public CardDetailsResponse revealCardDetails(String username, String pin) {
        // Authenticate with Transaction PIN
        transactionPinService.verifyPin(username, pin);

        Card card = getOrCreateCard(username);
        if (card == null || card.getAccount() == null) {
            throw new ResourceNotFoundException("Card or associated account not found");
        }
        if ("CLOSED".equalsIgnoreCase(card.getAccount().getStatus())) {
            throw new InvalidTransactionException("This account has been closed. Card access is not permitted.");
        }
        return new CardDetailsResponse(
                card.getCardNumber(),
                card.getCardHolderName(),
                card.getExpiryDate(),
                card.getCvv()
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public TransactionResponse processCardPayment(String username, CardPaymentRequest request) {
        if (request == null || request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransactionException("Payment amount must be greater than zero");
        }

        // 1. Load the customer's card (ownership via authenticated username)
        Card card = getOrCreateCard(username);
        if (card == null || card.getAccount() == null || card.getId() == null) {
            throw new ResourceNotFoundException("Card or associated account not found");
        }
        card = cardRepository.findByIdForUpdate(card.getId()).orElse(card);

        // 2. Read CURRENT cards.is_frozen from PostgreSQL before any balance mutation.
        //    JWT / cached frontend card objects are not consulted.
        assertCardNotFrozen(card);

        // 3. Lock linked account in PostgreSQL via pessimistic write lock
        Account account = accountRepository.findByIdForUpdate(card.getAccount().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Linked account not found"));

        // 4. Account freeze is independent: FROZEN account still blocks all money movement
        AccountService.validateAccountCanTransact(account, "Account");

        // 5. Permission toggles cannot bypass freeze (freeze already rejected above)
        if (Boolean.FALSE.equals(card.getOnlinePayments())) {
            throw new InvalidTransactionException("Online card payments are disabled for this card.");
        }

        // 6. Daily limit check
        if (card.getDailyLimit() != null && request.getAmount().compareTo(card.getDailyLimit()) > 0) {
            throw new InvalidTransactionException("Card daily transaction limit exceeded (Limit: ₹" + card.getDailyLimit() + ")");
        }

        // 7. Balance check
        if (request.getAmount().compareTo(account.getBalance()) > 0) {
            throw new InsufficientBalanceException("Insufficient account balance for card payment");
        }

        // 8. PIN check if pin is provided
        if (request.getPin() != null && !request.getPin().isBlank()) {
            transactionPinService.verify(username, request.getPin());
        }

        // 9. Debit balance
        BigDecimal newBalance = account.getBalance().subtract(request.getAmount());
        account.setBalance(newBalance);
        accountRepository.save(account);

        // 10. Save transaction
        String merchant = (request.getMerchant() != null && !request.getMerchant().isBlank())
                ? request.getMerchant().trim()
                : "Merchant";
        String desc = (request.getDescription() != null && !request.getDescription().isBlank())
                ? request.getDescription().trim()
                : "Card Payment to " + merchant;

        Transaction transaction = Transaction.builder()
                .transactionRef("CARD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .username(username)
                .description(desc)
                .amount(request.getAmount().negate())
                .balance(newBalance)
                .type(TransactionType.WITHDRAWAL)
                .account(account)
                .build();

        Transaction savedTx = transactionRepository.save(transaction);
        notificationService.createNotification(username, "Card Payment Successful",
                "Debited ₹" + request.getAmount() + " for payment to " + merchant, "TRANSACTION");

        return TransactionResponse.builder()
                .id(savedTx.getId())
                .transactionRef(savedTx.getTransactionRef())
                .username(savedTx.getUsername())
                .description(savedTx.getDescription())
                .amount(savedTx.getAmount())
                .balance(savedTx.getBalance())
                .type(savedTx.getType())
                .createdAt(savedTx.getCreatedAt())
                .build();
    }

    private void validateCardAndAccount(Card card) {
        if (card == null || card.getAccount() == null) {
            throw new ResourceNotFoundException("Card or associated account not found");
        }
        AccountService.validateAccountCanTransact(card.getAccount(), "Account");
        assertCardNotFrozen(card);
    }

    public void assertCardAllowsFinancialOperations(Account account) {
        assertCardAllowsFinancialOperations(account, "Account");
    }

    public void assertCardAllowsFinancialOperations(Account account, String rolePrefix) {
        if (account == null) {
            return;
        }
        cardRepository.findByAccount(account).ifPresent(card -> {
            if (isCardFrozenInDatabase(card)) {
                if ("Recipient account".equalsIgnoreCase(rolePrefix) || "Recipient".equalsIgnoreCase(rolePrefix)) {
                    throw new InvalidTransactionException("Recipient account is frozen. Transactions are not permitted.");
                }
                throw new InvalidTransactionException(CARD_FROZEN_MESSAGE);
            }
        });
    }

    private void assertCardNotFrozen(Card card) {
        if (isCardFrozenInDatabase(card)) {
            throw new InvalidTransactionException(CARD_FROZEN_MESSAGE);
        }
    }

    private boolean isCardFrozenInDatabase(Card card) {
        if (card == null) {
            return false;
        }
        Boolean dbFrozen = card.getId() != null ? cardRepository.readIsFrozenById(card.getId()) : null;
        if (dbFrozen != null) {
            return Boolean.TRUE.equals(dbFrozen);
        }
        return Boolean.TRUE.equals(card.getIsFrozen());
    }

    private CardResponse mapToResponse(Card card) {
        CardResponse res = new CardResponse();
        res.setId(card.getId());
        // Mask card number: "•••• •••• •••• 0000"
        String full = card.getCardNumber();
        String last4 = full.length() >= 4 ? full.substring(full.length() - 4) : "0000";
        res.setMaskedCardNumber("•••• •••• •••• " + last4);
        res.setCardHolderName(card.getCardHolderName());
        res.setExpiryDate(card.getExpiryDate());
        res.setIsFrozen(Boolean.TRUE.equals(card.getIsFrozen()));
        res.setOnlinePayments(card.getOnlinePayments());
        res.setContactless(card.getContactless());
        res.setInternational(card.getInternational());
        res.setAtmWithdrawals(card.getAtmWithdrawals());
        res.setDailyLimit(card.getDailyLimit());
        res.setMonthlyLimit(card.getMonthlyLimit());
        return res;
    }
}
