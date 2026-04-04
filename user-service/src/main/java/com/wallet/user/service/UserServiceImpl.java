package com.wallet.user.service;

import com.wallet.user.entity.User;
import com.wallet.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.beans.factory.annotation.Autowired;
@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Override
    public User registerUser(User user) {
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        User savedUser = userRepository.save(user);

        kafkaTemplate.send("user-created-topic", savedUser.getId().toString());
        // ADD THIS LOG LINE:
        System.out.println("DEBUG: Sending message to Kafka for User ID: " + savedUser.getId());

        try {
            kafkaTemplate.send("user-created-topic", savedUser.getId().toString());
            System.out.println("DEBUG: Kafka send command executed successfully!");
        } catch (Exception e) {
            System.err.println("DEBUG ERROR: Kafka send failed: " + e.getMessage());
        }
    
        return savedUser;
    }
    @Override
    public String loginUser(String username, String password) {
        User user = userRepository.findByUsername(username)
            .orElseThrow(() -> new RuntimeException("User not found!"));

        // This is the magic line that compares plain text to the hash
        if (passwordEncoder.matches(password, user.getPassword())) {
            return "Login Successful!"; 
        } else {
            throw new RuntimeException("Invalid credentials!");
        }
    }
    @Override
public void deleteUser(Long userId) {
    userRepository.deleteById(userId);
    
    // Tell the rest of the system this user is gone!
    kafkaTemplate.send("user-deleted-topic", userId.toString());
    
    System.out.println("LOG: Sent delete event to Kafka for User ID: " + userId);
}
}