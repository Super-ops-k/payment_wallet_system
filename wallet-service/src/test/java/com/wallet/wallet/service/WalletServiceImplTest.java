package com.wallet.wallet.service;

import com.wallet.wallet.dto.TransferRequest;
import com.wallet.wallet.entity.Wallet;
import com.wallet.wallet.entity.Transaction;
import com.wallet.wallet.exception.WalletException;
import com.wallet.wallet.repository.TransactionRepository;
import com.wallet.wallet.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

// Explicitly importing Mockito and JUnit methods to clear "undefined" errors
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class WalletServiceImplTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private WalletServiceImpl walletService;

    private Wallet senderWallet;
    private Wallet receiverWallet;

    @BeforeEach
    void setUp() {
        senderWallet = Wallet.builder()
                .userId(1L).balance(new BigDecimal("1000.00")).build();
        receiverWallet = Wallet.builder()
                .userId(2L).balance(new BigDecimal("500.00")).build();
    }

    @Test
    void testTransferMoney_Success() {
        TransferRequest request = new TransferRequest();
        request.setSenderId(1L);
        request.setReceiverId(2L);
        request.setAmount(new BigDecimal("200.00"));
        request.setIdempotencyKey("test-key-123");

        // Mocking behavior
        when(transactionRepository.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        when(walletRepository.findByUserIdWithLock(1L)).thenReturn(Optional.of(senderWallet));
        when(walletRepository.findByUserIdWithLock(2L)).thenReturn(Optional.of(receiverWallet));
        when(transactionRepository.save(any())).thenReturn(new Transaction());

        String result = walletService.transferMoney(request);

        assertTrue(result.contains("TXN_SUCCESS"));
        assertEquals(new BigDecimal("800.00"), senderWallet.getBalance());
        assertEquals(new BigDecimal("700.00"), receiverWallet.getBalance());
        
        verify(walletRepository, times(2)).save(any());
    }

    @Test
    void testTransferMoney_InsufficientFunds() {
        TransferRequest request = new TransferRequest();
        request.setSenderId(1L);
        request.setReceiverId(2L);
        request.setAmount(new BigDecimal("5000.00"));
        request.setIdempotencyKey("test-key-456");

        when(walletRepository.findByUserIdWithLock(1L)).thenReturn(Optional.of(senderWallet));
        when(walletRepository.findByUserIdWithLock(2L)).thenReturn(Optional.of(receiverWallet));

        assertThrows(WalletException.class, () -> walletService.transferMoney(request));
        verify(transactionRepository, never()).save(any());
    }
}