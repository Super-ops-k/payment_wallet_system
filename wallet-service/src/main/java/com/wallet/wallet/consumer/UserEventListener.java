package com.wallet.wallet.consumer;

import com.wallet.wallet.entity.Wallet;
import com.wallet.wallet.repository.WalletRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;

@Service
public class UserEventListener {

    @Autowired
    private WalletRepository walletRepository;

    // This method "listens" to the Kafka topic
    @KafkaListener(topics = "user-created-topic", groupId = "wallet-group")
    public void consumeUserCreated(String userId) {
        System.out.println("LOG: Received message from Kafka. User ID: " + userId);
        
        try {
            // Create the wallet for the new user
            Wallet wallet = Wallet.builder()
                    .userId(Long.parseLong(userId))
                    .balance(BigDecimal.ZERO) // Start with 0 balance
                    .currency("INR")
                    .build();
            
            walletRepository.save(wallet);
            System.out.println("LOG: Wallet successfully initialized for User: " + userId);
        } catch (Exception e) {
            System.err.println("LOG ERROR: Failed to create wallet for user " + userId + ": " + e.getMessage());
        }
    }
    @KafkaListener(topics = "user-deleted-topic", groupId = "wallet-group")
public void consumeUserDeleted(String userIdStr) {
    Long userId = Long.parseLong(userIdStr);
    
    walletRepository.findByUserId(userId).ifPresent(wallet -> {
        walletRepository.delete(wallet);
        System.out.println("LOG: Cleanup successful. Deleted wallet for User: " + userId);
    });
}
}