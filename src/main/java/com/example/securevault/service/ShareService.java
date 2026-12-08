package com.example.securevault.service;

import com.example.securevault.model.Secret;
import com.example.securevault.repository.SecretRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import com.example.securevault.util.EncryptionUtil;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import com.example.securevault.model.User;
import com.example.securevault.repository.UserRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.beans.factory.annotation.Value;

@Service
@RequiredArgsConstructor
public class ShareService {

    private final StringRedisTemplate redisTemplate;
    private final SecretRepository secretRepository;
    private final EncryptionUtil encryptionUtil;
    private final UserRepository userRepository;
    @Value("${app.base-url:http://localhost:8080}")
    private String baseUrl;

    public String generateShareLink(Long secretId) {

        String email = SecurityContextHolder.getContext()
                .getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Secret secret = secretRepository.findById(secretId)
                .orElseThrow(() -> new RuntimeException("Secret not found"));

        if (!secret.getOwner().getId().equals(user.getId())) {
            throw new RuntimeException("Secret not found");
        }

        String token = UUID.randomUUID().toString();
        redisTemplate.opsForValue().set(
                "share:" + token,
                secretId.toString(),
                1,
                TimeUnit.HOURS
        );
        return baseUrl + "/share/" + token;
    }

    public String accessSharedSecret(String token) throws Exception {

        String secretId = redisTemplate.opsForValue().getAndDelete("share:" + token);
        if (secretId == null) {
            throw new RuntimeException("Link expired or invalid");
        }


        Secret secret = secretRepository.findById(Long.parseLong(secretId))
                .orElseThrow(() -> new RuntimeException("Secret not found"));

        return encryptionUtil.decrypt(secret.getEncryptedValue());
    }
}