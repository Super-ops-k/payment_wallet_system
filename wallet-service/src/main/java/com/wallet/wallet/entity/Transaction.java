package com.wallet.wallet.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Transaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private Long senderId;
    private Long receiverId;
    private BigDecimal amount;
    
    @Enumerated(EnumType.STRING)
    private TransactionStatus status;
    
    private String type; // e.g., "TRANSFER", "ADD_MONEY"
    private LocalDateTime timestamp;

    @Column(unique = true) // Crucial: Prevents duplicate records at the DB level
    private String idempotencyKey;
}