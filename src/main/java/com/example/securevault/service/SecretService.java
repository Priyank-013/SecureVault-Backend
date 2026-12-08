package com.example.securevault.service;

import com.example.securevault.dto.SecretRequest;
import com.example.securevault.dto.SecretResponse;
import com.example.securevault.model.AccessLog;
import com.example.securevault.model.Secret;
import com.example.securevault.model.User;
import com.example.securevault.repository.AccessLogRepository;
import com.example.securevault.repository.SecretRepository;
import com.example.securevault.repository.UserRepository;
import com.example.securevault.util.EncryptionUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SecretService {

    private final SecretRepository secretRepository;
    private final UserRepository userRepository;
    private final EncryptionUtil encryptionUtil;
    private final AccessLogRepository accessLogRepository;

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext()
                .getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    private Secret getOwnedSecret(Long id, User user) {
        Secret secret = secretRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Secret not found"));
        if (!secret.getOwner().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized");
        }
        return secret;
    }

    public SecretResponse addSecret(SecretRequest request) throws Exception {
        User user = getCurrentUser();
        Secret secret = new Secret();
        secret.setName(request.getName());
        secret.setEncryptedValue(encryptionUtil.encrypt(request.getValue()));
        secret.setOwner(user);
        Secret saved = secretRepository.save(secret);
        return mapToResponse(saved, request.getValue());
    }

    public List<SecretResponse> getAllSecrets() {
        User user = getCurrentUser();
        return secretRepository.findByOwner(user).stream()
                .map(s -> mapToResponse(s, null))
                .toList();
    }

    public SecretResponse revealSecret(Long id, HttpServletRequest request) throws Exception {
        User user = getCurrentUser();
        Secret secret = getOwnedSecret(id, user);

        AccessLog log = new AccessLog();
        log.setSecret(secret);
        log.setUser(user);
        log.setIpAddress(request.getRemoteAddr());
        accessLogRepository.save(log);

        return mapToResponse(secret, encryptionUtil.decrypt(secret.getEncryptedValue()));
    }

    private SecretResponse mapToResponse(Secret secret, String plainValue) {
        SecretResponse response = new SecretResponse();
        response.setId(secret.getId());
        response.setName(secret.getName());
        response.setValue(plainValue);
        return response;
    }

    public List<AccessLog> getAccessLogs(Long secretId) {
        User user = getCurrentUser();
        Secret secret = getOwnedSecret(secretId, user);
        return accessLogRepository.findBySecret(secret);
    }

    public void deleteSecret(Long id) {
        User user = getCurrentUser();
        Secret secret = getOwnedSecret(id, user);
        List<AccessLog> logs = accessLogRepository.findBySecret(secret);
        accessLogRepository.deleteAll(logs);
        secretRepository.delete(secret);
    }
}