package com.QAQxianyuQAQ.www.security;

import com.QAQxianyuQAQ.www.config.AppProperties;
import com.QAQxianyuQAQ.www.entity.UserAccount;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.text.ParseException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private final AppProperties properties;
    private final RSAPrivateKey privateKey;
    private final RSAPublicKey publicKey;

    public JwtService(AppProperties properties) {
        this.properties = properties;
        KeyPair pair = loadOrGenerate(properties.jwt().privateKey(), properties.jwt().publicKey());
        this.privateKey = (RSAPrivateKey) pair.getPrivate();
        this.publicKey = (RSAPublicKey) pair.getPublic();
    }

    public IssuedAccessToken issue(UserAccount user) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = now.plus(properties.jwt().accessTtl());
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(properties.jwt().issuer())
                .subject(Long.toString(user.getId()))
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiresAt))
                .claim("role", user.getRole())
                .claim("departmentId", user.getDepartmentId())
                .claim("tokenVersion", user.getTokenVersion())
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(JOSEObjectType.JWT).build(), claims);
        try {
            jwt.sign(new RSASSASigner(privateKey));
        } catch (JOSEException exception) {
            throw new IllegalStateException("Cannot sign access token", exception);
        }
        return new IssuedAccessToken(jwt.serialize(), expiresAt);
    }

    public AccessClaims verify(String token) {
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            if (!JWSAlgorithm.RS256.equals(jwt.getHeader().getAlgorithm())
                    || !jwt.verify(new RSASSAVerifier(publicKey))) return null;
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            Instant expiresAt = claims.getExpirationTime().toInstant();
            if (!properties.jwt().issuer().equals(claims.getIssuer()) || !expiresAt.isAfter(Instant.now())) return null;
            return new AccessClaims(
                    Long.parseLong(claims.getSubject()),
                    ((Number) claims.getClaim("departmentId")).longValue(),
                    claims.getStringClaim("role"),
                    ((Number) claims.getClaim("tokenVersion")).intValue(),
                    expiresAt);
        } catch (ParseException | JOSEException | RuntimeException exception) {
            return null;
        }
    }

    private KeyPair loadOrGenerate(String encodedPrivate, String encodedPublic) {
        if (encodedPrivate == null || encodedPrivate.isBlank() || encodedPublic == null || encodedPublic.isBlank()) {
            try {
                KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
                generator.initialize(2048);
                log.warn("JWT keys are not configured; generated an ephemeral local key pair");
                return generator.generateKeyPair();
            } catch (Exception exception) {
                throw new IllegalStateException("Cannot generate local JWT key", exception);
            }
        }
        try {
            KeyFactory factory = KeyFactory.getInstance("RSA");
            PrivateKey privateKey = factory.generatePrivate(new PKCS8EncodedKeySpec(decodePem(encodedPrivate)));
            PublicKey publicKey = factory.generatePublic(new X509EncodedKeySpec(decodePem(encodedPublic)));
            return new KeyPair(publicKey, privateKey);
        } catch (Exception exception) {
            throw new IllegalStateException("Configured JWT keys are invalid", exception);
        }
    }

    private byte[] decodePem(String value) {
        String cleaned = value.replace("\\n", "\n")
                .replaceAll("-----BEGIN [^-]+-----", "")
                .replaceAll("-----END [^-]+-----", "")
                .replaceAll("\\s", "");
        return Base64.getDecoder().decode(cleaned);
    }

    public record IssuedAccessToken(String value, Instant expiresAt) {}
    public record AccessClaims(long userId, long departmentId, String role, int tokenVersion, Instant expiresAt) {}
}
